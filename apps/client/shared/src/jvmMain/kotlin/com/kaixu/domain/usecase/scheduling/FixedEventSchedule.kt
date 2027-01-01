package com.kaixu.domain.usecase.scheduling

import com.kaixu.core.platform.LocalZone
import com.kaixu.core.platform.CalendarDate
import com.kaixu.storage.WorkSessionDao
import com.kaixu.storage.WorkspaceDao
import java.util.UUID
import com.kaixu.data.datasource.FixedEventDataSource
import com.kaixu.domain.model.scheduling.EditScope
import com.kaixu.domain.model.scheduling.FixedEvent
import com.kaixu.domain.model.scheduling.FixedEventDraft
import com.kaixu.domain.model.scheduling.FixedEventNotes
import com.kaixu.domain.model.scheduling.Recurrence
import com.kaixu.domain.model.scheduling.ScheduleOccurrence
import com.kaixu.domain.repository.LocalTransaction
import com.kaixu.domain.validation.scheduling.FixedEventForm

enum class ScheduleConflictKind { EVENT, WORK_SESSION }

/** 保存前发现的本人日程重叠项。 */
data class ScheduleConflict(
    val kind: ScheduleConflictKind,
    val id: String,
    val title: String,
    val startsAt: Long,
    val endsAt: Long,
    val revision: Long,
)

/** 用户确认绑定当次输入；表单或范围变化后必须重新确认。 */
data class FixedEventConfirmation(
    val key: String,
    val conflicts: List<ScheduleConflict>,
)

sealed interface FixedEventSaveResult {
    data class Saved(val event: FixedEvent) : FixedEventSaveResult
    data class NeedsConfirmation(val confirmation: FixedEventConfirmation) : FixedEventSaveResult
}

/**
 * 固定事件的写入口：创建、编辑、删除，含工作区归属、冲突确认与每周重复范围。
 * 所有读取和写入都在同一事务中；需要用户确认时先结束事务并返回快照，
 * 不跨越用户交互持有数据库锁。
 */
class FixedEventSchedule(
    private val events: FixedEventDataSource,
    private val sessions: WorkSessionDao,
    private val workspaces: WorkspaceDao,
    private val ownerUserId: String,
    private val transaction: LocalTransaction,
    private val zone: LocalZone,
) {

    class FutureExceptionExists(val affected: List<FixedEvent>) : IllegalStateException()

    private fun ruleZone(event: FixedEvent): LocalZone =
        if (event.isRecurring) LocalZone.of(requireNotNull(event.seriesTimezone) { "请先核对系列原时区。" })
        else zone

    private suspend fun protectExceptions(id: String, cut: String) {
        val affected = events.listOverridesIncludingDeleted()
            .filter { it.seriesId == id && it.originalDate.orEmpty() >= cut }
            .sortedBy { it.originalDate }
        if (affected.isNotEmpty()) throw FutureExceptionExists(affected)
    }

    suspend fun create(
        draft: FixedEventDraft,
        confirmed: FixedEventConfirmation? = null,
    ): FixedEventSaveResult = transaction.run {
        val normalized = FixedEventForm.normalizedDraft(draft, zone)
        requireWorkspace(normalized.workspaceId)
        val ranges = Recurrence.proposedRanges(normalized, zone)
        val conflicts = findConflicts(ranges, excludeEventIds = emptySet(), excludeSeriesId = null)
        val key = confirmationKey(normalized, originalDate = null, scope = null)
        if (conflicts.isNotEmpty() && confirmed != FixedEventConfirmation(key, conflicts)) {
            return@run FixedEventSaveResult.NeedsConfirmation(FixedEventConfirmation(key, conflicts))
        }
        val saved = events.createEvent(
            FixedEvent(
                id = UUID.randomUUID().toString(),
                title = normalized.title,
                localNotes = normalized.localNotes ?: FixedEventNotes(),
                startsAt = normalized.startsAt,
                endsAt = normalized.endsAt,
                description = normalized.description,
                workspaceId = normalized.workspaceId,
                createdBy = ownerUserId,
                reminderOffsetMinutes = normalized.reminderOffsetMinutes,
                repeatWeekdays = normalized.repeatWeekdays,
                repeatUntil = normalized.repeatUntil,
                seriesTimezone = zone.id.takeIf { normalized.repeatWeekdays != null },
            ),
        )
        FixedEventSaveResult.Saved(saved)
    }

    /**
     * 编辑事件。
     * [originalDate] 为空表示编辑单次事件或整条序列行；非空表示编辑重复序列中的某次课次，
     * 此时 [scope] 决定只改本次还是截断并新建后续序列。
     */
    suspend fun update(
        target: FixedEvent,
        draft: FixedEventDraft,
        originalDate: String? = null,
        scope: EditScope = EditScope.THIS_OCCURRENCE,
        expectedOverride: Long? = null,
        confirmed: FixedEventConfirmation? = null,
    ): FixedEventSaveResult = transaction.run {
        val current = requireNotNull(events.findEventById(target.id)) { "事件已不可用，请刷新后重试。" }
        require(current == target) { "事件已更新，请重新核对。" }
        require(current.createdBy == ownerUserId) { "只能编辑本人的事件。" }
        // 用户编辑期间工作区可能已归档，写入前重新核对。
        requireWorkspace(current.workspaceId)
        val seriesZone = ruleZone(current)
        if (originalDate != null) {
            require(CalendarDate.isValidDate(originalDate) &&
                originalDate >= seriesZone.localDateOf(current.startsAt) &&
                originalDate <= current.repeatUntil.orEmpty() &&
                CalendarDate.isoWeekday(originalDate) in current.repeatWeekdays.orEmpty()) { "原定日期不属于该系列。" }
        }
        if (originalDate != null && scope == EditScope.THIS_AND_FUTURE) {
            protectExceptions(current.id, originalDate)
        }
        val normalized = FixedEventForm.normalizedDraft(draft, seriesZone)
        requireWorkspace(normalized.workspaceId)
        val ranges = Recurrence.proposedRanges(normalized, seriesZone)
        val excludeIds = mutableSetOf(current.id)
        val existingOverride = if (originalDate != null) {
            events.listOverridesIncludingDeleted()
                .firstOrNull { it.seriesId == current.id && it.originalDate == originalDate }
                ?.also { if (!it.isCancelled) excludeIds += it.id }
        } else null
        if (current.repeatWeekdays != null && originalDate != null && scope == EditScope.THIS_AND_FUTURE) {
            require(CalendarDate.compareDates(seriesZone.localDateOf(normalized.startsAt), originalDate) >= 0) {
                "本次及后续的开始日期不能早于所选课次原定日期；如需提前，请选择仅本次。"
            }
            val weekdays = normalized.repeatWeekdays ?: current.repeatWeekdays
            require(CalendarDate.isoWeekday(seriesZone.localDateOf(normalized.startsAt)) in weekdays) {
                "本次开始日期的星期不在重复规则中，请调整开始日期或重复星期。"
            }
        }
        require(existingOverride?.revision == expectedOverride) { "课次已更新，请重新核对。" }
        requireAffectedOverrideWorkspaces(current, originalDate, scope)
        val excludeSeriesId = if (originalDate != null) current.id else null
        val conflicts = findConflicts(ranges, excludeIds, excludeSeriesId, originalDate, scope)
        val key = confirmationKey(normalized, originalDate, scope)
        if (conflicts.isNotEmpty() && confirmed != FixedEventConfirmation(key, conflicts)) {
            return@run FixedEventSaveResult.NeedsConfirmation(FixedEventConfirmation(key, conflicts))
        }

        when {
            originalDate == null -> {
                val proposed = current.copy(
                    localNotes = normalized.localNotes ?: current.localNotes,
                    title = normalized.title,
                    description = normalized.description,
                    startsAt = normalized.startsAt,
                    endsAt = normalized.endsAt,
                    workspaceId = normalized.workspaceId,
                    reminderOffsetMinutes = normalized.reminderOffsetMinutes,
                    repeatWeekdays = normalized.repeatWeekdays,
                    repeatUntil = normalized.repeatUntil,
                )
                check(events.updateEvent(proposed)) { "事件已不可用，请刷新后重试。" }
                FixedEventSaveResult.Saved(proposed)
            }
            scope == EditScope.THIS_OCCURRENCE -> {
                require(existingOverride?.isCancelled != true) { "该课次已取消。" }
                val reusable = existingOverride?.takeUnless { it.isCancelled }
                val override = FixedEvent(
                    localNotes = normalized.localNotes ?: reusable?.localNotes ?: current.localNotes.rescheduled(originalDate, ""),
                    id = reusable?.id ?: UUID.randomUUID().toString(),
                    title = normalized.title,
                    startsAt = normalized.startsAt,
                    endsAt = normalized.endsAt,
                    description = normalized.description,
                    workspaceId = normalized.workspaceId,
                    createdBy = ownerUserId,
                    reminderOffsetMinutes = normalized.reminderOffsetMinutes,
                    seriesId = current.id,
                    originalDate = originalDate,
                    isOverride = true,
                )
                val saved = if (reusable == null) {
                    events.createEvent(override)
                } else {
                    check(events.updateEvent(override)) { "课次已不可用，请刷新后重试。" }
                    override
                }
                FixedEventSaveResult.Saved(saved)
            }
            else -> {
                // 截断旧序列，再以所选课次为新起点建立后续序列。
                val dayBefore = CalendarDate.plusDays(originalDate, -1L)
                val oldSeriesChanged = if (CalendarDate.compareDates(dayBefore, seriesZone.localDateOf(current.startsAt)) < 0) {
                    events.deleteEventById(current.id)
                } else {
                    events.truncateSeriesUntil(current.id, dayBefore)
                }
                check(oldSeriesChanged) {
                    "序列已不可用，请刷新后重试。"
                }
                val next = events.createEvent(
                    FixedEvent(
                        localNotes = normalized.localNotes ?: current.localNotes.rescheduled(originalDate, seriesZone.localDateOf(normalized.startsAt)),
                        id = UUID.randomUUID().toString(),
                        title = normalized.title,
                        startsAt = normalized.startsAt,
                        endsAt = normalized.endsAt,
                        description = normalized.description,
                        workspaceId = normalized.workspaceId,
                        createdBy = ownerUserId,
                        reminderOffsetMinutes = normalized.reminderOffsetMinutes,
                        repeatWeekdays = normalized.repeatWeekdays ?: current.repeatWeekdays,
                        repeatUntil = normalized.repeatUntil ?: current.repeatUntil,
                        seriesTimezone = current.seriesTimezone,
                    ),
                )
                FixedEventSaveResult.Saved(next)
            }
        }
    }

    /**
     * 删除事件。[originalDate] 为空表示删除整条记录（序列会连带隐藏其课次）；
     * 非空时按 [scope] 取消本次或截断后续。
     */
    suspend fun delete(
        target: FixedEvent,
        originalDate: String? = null,
        scope: EditScope = EditScope.THIS_OCCURRENCE,
        expectedOverride: Long? = null,
    ): Boolean = transaction.run {
        val current = events.findEventById(target.id) ?: return@run false
        require(current == target) { "事件已更新，请重新核对。" }
        require(current.createdBy == ownerUserId) { "只能删除本人的事件。" }
        requireWorkspace(current.workspaceId)
        val seriesZone = ruleZone(current)
        if (originalDate != null) {
            require(CalendarDate.isValidDate(originalDate) &&
                originalDate >= seriesZone.localDateOf(current.startsAt) &&
                originalDate <= current.repeatUntil.orEmpty() &&
                CalendarDate.isoWeekday(originalDate) in current.repeatWeekdays.orEmpty()) { "原定日期不属于该系列。" }
        }
        if (originalDate != null && scope == EditScope.THIS_AND_FUTURE) {
            protectExceptions(current.id, originalDate)
        }
        requireAffectedOverrideWorkspaces(current, originalDate, scope)
        when {
            originalDate == null -> {
                if (current.repeatWeekdays != null) {
                    events.listOverridesIncludingDeleted()
                        .filter { it.seriesId == current.id && !it.isCancelled }
                        .forEach { events.deleteEventById(it.id) }
                }
                events.deleteEventById(current.id)
            }
            scope == EditScope.THIS_OCCURRENCE -> cancelOccurrence(current, originalDate, expectedOverride)
            else -> {
                val dayBefore = CalendarDate.plusDays(originalDate, -1L)
                if (CalendarDate.compareDates(dayBefore, seriesZone.localDateOf(current.startsAt)) < 0) {
                    events.deleteEventById(current.id)
                } else {
                    events.truncateSeriesUntil(current.id, dayBefore)
                }
            }
        }
    }

    /** 日/周视图使用的展开结果；窗口为半开区间。 */
    suspend fun occurrences(windowStart: Long, windowEnd: Long): List<ScheduleOccurrence> {
        require(windowEnd > windowStart) { "结束时间必须晚于开始时间。" }
        val all = events.listEvents().filter { it.createdBy == ownerUserId }
        val overrides = events.listOverridesIncludingDeleted()
        return Recurrence.expand(all, overrides, windowStart, windowEnd, zone)
    }

    private suspend fun cancelOccurrence(current: FixedEvent, originalDate: String, expectedOverride: Long?): Boolean {
        val existing = events.listOverridesIncludingDeleted()
            .firstOrNull { it.seriesId == current.id && it.originalDate == originalDate }
        if (existing?.isCancelled == true) return false
        require(existing?.revision == expectedOverride) { "课次已更新，请重新核对。" }
        if (existing != null) return events.deleteEventById(existing.id)
        val seriesZone = ruleZone(current)
        val timeOfDay = seriesZone.localTimeOfDayMillis(current.startsAt)
        val duration = current.endsAt - current.startsAt
        val start = seriesZone.atLocalDateTimeMillis(originalDate, timeOfDay)
        val tombstone = events.createEvent(
            FixedEvent(
                id = UUID.randomUUID().toString(),
                title = current.title,
                startsAt = start,
                endsAt = start + duration,
                createdBy = ownerUserId,
                seriesId = current.id,
                originalDate = originalDate,
                isOverride = true,
            ),
        )
        check(events.deleteEventById(tombstone.id))
        return true
    }

    private suspend fun findConflicts(
        ranges: List<Pair<Long, Long>>,
        excludeEventIds: Set<String>,
        excludeSeriesId: String?,
        originalDate: String? = null,
        scope: EditScope? = null,
    ): List<ScheduleConflict> {
        if (ranges.isEmpty()) return emptyList()
        val minStart = ranges.minOf { it.first }
        val maxEnd = ranges.maxOf { it.second }
        val all = events.listEvents()
        val overrides = events.listOverridesIncludingDeleted()
        val occurrences = Recurrence.expand(all, overrides, minStart, maxEnd, zone)
        val eventConflicts = occurrences
            .filter { it.createdBy == ownerUserId }
            .filter { occurrence ->
                // 仅排除正在修改的课次，不能忽略同系列中其他实际重叠的课次。
                val excluded = if (excludeSeriesId != null && occurrence.seriesId == excludeSeriesId) {
                    occurrence.originalDate == originalDate || (scope == EditScope.THIS_AND_FUTURE &&
                        occurrence.originalDate.orEmpty() >= originalDate.orEmpty())
                } else occurrence.eventId in excludeEventIds
                !excluded &&
                    ranges.any { (start, end) -> overlaps(start, end, occurrence.startsAt, occurrence.endsAt) }
            }
            .map {
                ScheduleConflict(ScheduleConflictKind.EVENT, it.key, it.title, it.startsAt, it.endsAt, it.eventRevision)
            }
        val sessionConflicts = sessions.listInRange(ownerUserId, minStart, maxEnd)
            .filter { it.ownerUserId == ownerUserId && it.status != "CANCELLED" }
            .filter { session -> ranges.any { (start, end) -> overlaps(start, end, session.startsAt, session.endsAt) } }
            .map {
                ScheduleConflict(ScheduleConflictKind.WORK_SESSION, it.id, "我的工作时段", it.startsAt, it.endsAt, it.localRevision)
            }
        return (eventConflicts + sessionConflicts)
            .distinctBy { it.kind to it.id }
            .sortedWith(compareBy({ it.startsAt }, { it.id }))
    }

    private fun overlaps(aStart: Long, aEnd: Long, bStart: Long, bEnd: Long): Boolean =
        aStart < bEnd && bStart < aEnd

    private suspend fun requireWorkspace(workspaceId: String?) {
        if (workspaceId == null) return
        val workspace = requireNotNull(workspaces.findById(workspaceId)) { "所选工作区不存在或不可用。" }
        require(workspace.ownerUserId == ownerUserId && workspace.status == "ACTIVE" && workspace.archivedAt == null) {
            "只能关联本人进行中的工作区。"
        }
    }

    /** A moved occurrence can belong to a different workspace from its series. */
    private suspend fun requireAffectedOverrideWorkspaces(
        current: FixedEvent,
        originalDate: String?,
        scope: EditScope,
    ) {
        if (current.repeatWeekdays == null) return
        events.listOverridesIncludingDeleted()
            .filter { override ->
                override.seriesId == current.id && !override.isCancelled && when {
                    originalDate == null -> true
                    scope == EditScope.THIS_OCCURRENCE -> override.originalDate == originalDate
                    else -> override.originalDate?.let { CalendarDate.compareDates(it, originalDate) >= 0 } == true
                }
            }
            .forEach { requireWorkspace(it.workspaceId) }
    }

    private fun confirmationKey(draft: FixedEventDraft, originalDate: String?, scope: EditScope?): String =
        listOf(
            draft.title, draft.startsAt, draft.endsAt, draft.workspaceId,
            draft.repeatWeekdays?.joinToString(","), draft.repeatUntil,
            draft.reminderOffsetMinutes, originalDate, scope,
        ).joinToString("|")
}
