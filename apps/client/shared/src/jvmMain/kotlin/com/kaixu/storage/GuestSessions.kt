package com.kaixu.storage

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.kaixu.core.platform.LocalZone
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

data class SessionDraft(val taskId: String, val start: Long, val end: Long, val editing: WorkSessionEntity? = null)

enum class ConflictKind { EVENT, SESSION }

data class ScheduleConflict(
    val kind: ConflictKind, val id: String, val title: String,
    val start: Long, val end: Long, val revision: Long,
)

sealed interface SaveResult
data class SavedSession(val row: WorkSessionEntity) : SaveResult
@ConsistentCopyVisibility
data class ScheduleWarning internal constructor(
    val draft: SessionDraft,
    val conflicts: List<ScheduleConflict>,
    val deadline: Long?,
    val zone: ZoneId,
) : SaveResult {
    fun confirm(overlaps: Boolean, overdue: Boolean): ScheduleConfirmation? =
        if ((conflicts.isEmpty() || overlaps) && (deadline == null || overdue)) ScheduleConfirmation(this) else null
}

class ScheduleConfirmation internal constructor(internal val warning: ScheduleWarning)

/** 访客工作时段存储。时间为 UTC 毫秒，查询区间为 [start, end)。 */
class GuestSessions internal constructor(private val database: KaiXuDatabase) {
    private val dao = database.workSessionDao()

    suspend fun forTask(taskId: String) = dao.listByOwnerAndTask("guest", taskId)

    suspend fun inRange(start: Long, end: Long) = dao.listInRange("guest", start, end)

    suspend fun add(taskId: String, start: Long, end: Long) =
        requireSaved(save(SessionDraft(taskId, start, end)))

    suspend fun move(row: WorkSessionEntity, start: Long, end: Long) {
        requireSaved(save(SessionDraft(requireNotNull(row.taskId), start, end, row)))
    }

    private fun requireSaved(result: SaveResult): WorkSessionEntity {
        check(result is SavedSession) { "请先确认排期提醒" }
        return result.row
    }

    // 先取得写锁，避免两个保存请求同时读到空闲时段。
    suspend fun save(
        draft: SessionDraft,
        confirmed: ScheduleConfirmation? = null,
        zone: ZoneId = ZoneId.systemDefault(),
    ): SaveResult = database.useWriterConnection { connection ->
        connection.immediateTransaction {
            val (taskId, start, end, editing) = draft
            require(start < end && (editing == null || editing.taskId == taskId))
            val task = requireNotNull(database.taskDao().findById(taskId))
            val limit = task.deadlineAt ?: task.deadlineDate?.let {
                LocalDate.parse(it).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            }
            val late = limit?.takeIf { end > it }
            val conflicts = conflicts(draft, zone)
            if (late != null || conflicts.isNotEmpty()) {
                val warning = ScheduleWarning(draft, conflicts, late, zone)
                if (confirmed?.warning != warning) return@immediateTransaction warning
            }

            val now = System.currentTimeMillis()
            val overlap = conflicts.isNotEmpty()
            if (editing == null) {
                SavedSession(dao.addGuest(UUID.randomUUID().toString(), taskId, start, end, overlap, now))
            } else {
                dao.moveGuest(editing, start, end, overlap, now)
                SavedSession(forTask(taskId).single { it.id == editing.id })
            }
        }
    }

    private suspend fun conflicts(draft: SessionDraft, zone: ZoneId): List<ScheduleConflict> {
        val events = database.fixedEventDao().guestRows()
            .expandGuestRows(draft.start, draft.end, LocalZone.of(zone.id))
            .map { ScheduleConflict(ConflictKind.EVENT, it.key, it.title, it.startsAt, it.endsAt, it.eventRevision) }
        val sessions = inRange(draft.start, draft.end).filterNot { it.id == draft.editing?.id }.map { row ->
            val title = row.taskId?.let { database.taskDao().findById(it)?.title } ?: "个人时段"
            ScheduleConflict(ConflictKind.SESSION, row.id, title, row.startsAt, row.endsAt, row.localRevision)
        }
        return (events + sessions).sortedBy { it.start }
    }

    suspend fun cancel(row: WorkSessionEntity) {
        check(dao.cancelGuest(row.id, row.localRevision, System.currentTimeMillis()) == 1) {
            "时段已变化或不可取消"
        }
    }
}
