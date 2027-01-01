package com.kaixu.storage

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.kaixu.core.platform.LocalZone
import com.kaixu.data.datasource.FixedEventDataSource
import com.kaixu.data.mapper.toDomain
import com.kaixu.data.mapper.toEntity
import com.kaixu.domain.model.scheduling.*
import com.kaixu.domain.repository.LocalTransaction
import com.kaixu.domain.usecase.scheduling.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class EventSlot(
    val row: FixedEventEntity,
    val original: LocalDate,
    val seriesRevision: Long = row.localRevision,
) {
    val series get() = row.seriesId ?: row.id
    val overrideRevision get() = row.localRevision.takeIf { row.isOverride }
    val reminderAt get() = row.reminderOffsetMinutes?.let { row.startsAt - it * 60_000L }
    val location get() = row.toDomain().localNotes.location
    fun overlaps(start: Long, end: Long) = start < end && row.startsAt < end && start < row.endsAt
}

class ConfirmationRequired(val snapshot: FixedEventConfirmation) : IllegalStateException()

/** 对接 T02 的访客库。与 UI、提醒共用同一个实例，写事务完成后再唤醒提醒。 */
class GuestCalendar(store: GuestStore, val zone: ZoneId) {
    private val db = store.database
    private val dao = db.fixedEventDao()
    private val local = LocalZone.of(zone.id)
    private val changes = MutableStateFlow(0L)
    val revision = changes.asStateFlow()
    private val source = GuestEvents(dao)
    private val transaction = object : LocalTransaction {
        override suspend fun <T> run(block: suspend () -> T): T =
            db.useWriterConnection { it.immediateTransaction { block() } }
    }
    private val schedule = FixedEventSchedule(source, db.workSessionDao(), db.workspaceDao(), "guest", transaction, local)

    private fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    private fun midnight(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()
    suspend fun spaces() = db.workspaceDao().activeGuestSpaces()
    suspend fun sessions(from: LocalDate, until: LocalDate, workspace: String? = null): List<WorkSessionEntity> {
        require(from < until)
        val sessions = db.workSessionDao()
        return if (workspace == null) sessions.listInRange("guest", midnight(from), midnight(until))
        else sessions.guestWorkspaceWindow(midnight(from), midnight(until), workspace)
    }

    suspend fun unresolvedSeries() = dao.guestRows().filter {
        !it.isOverride && it.repeatWeekdays != null && it.deletedAt == null && it.seriesTimezone == null
    }

    suspend fun confirmTimezone(id: String, zoneId: String) {
        val verified = zoneId.trim()
        require(verified in ZoneId.getAvailableZoneIds()) { "请输入有效时区，如 Asia/Shanghai。" }
        transaction.run {
            val row = requireNotNull(dao.findById(id))
            row.workspaceId?.let { key ->
                val space = requireNotNull(db.workspaceDao().findById(key))
                require(space.ownerUserId == "guest" && space.status == "ACTIVE" && space.archivedAt == null)
            }
            check(dao.confirmTimezone(id, verified, System.currentTimeMillis()) == 1)
        }
        changes.update { it + 1 }
    }

    private fun saved(result: FixedEventSaveResult): String = when (result) {
        is FixedEventSaveResult.NeedsConfirmation -> throw ConfirmationRequired(result.confirmation)
        is FixedEventSaveResult.Saved -> {
            changes.update { it + 1 }
            result.event.id
        }
    }

    suspend fun create(title: String, start: Long, end: Long, workspace: String? = null,
                       location: String = "", weekdays: Set<Int> = emptySet(),
                       until: LocalDate? = null, reminder: Int? = null,
                       confirmed: FixedEventConfirmation? = null): String =
        saved(schedule.create(FixedEventDraft(title, start, end, workspaceId = workspace,
            localNotes = FixedEventNotes(location), repeatWeekdays = weekdays.takeIf { it.isNotEmpty() },
            repeatUntil = until?.toString(), reminderOffsetMinutes = reminder), confirmed))

    private suspend fun root(id: String) = requireNotNull(source.findEventById(id)) { "事件已不可用。" }
        .also { require(!it.isOverride) }

    suspend fun move(series: String, original: LocalDate, start: Long, end: Long,
                     confirmed: FixedEventConfirmation? = null, snapshot: EventSlot? = null) {
        val event = root(series)
        val existing = source.listOverridesIncludingDeleted().singleOrNull {
            it.seriesId == series && it.originalDate == original.toString()
        }
        snapshot?.let {
            require(it.series == series && it.original == original && it.seriesRevision == event.revision) {
                "系列已更新，请重新核对。"
            }
            require(it.overrideRevision == existing?.revision) { "课次已更新，请重新核对。" }
        }
        val value = existing ?: event
        val draft = FixedEventDraft(value.title, start, end, value.description, value.workspaceId,
            reminderOffsetMinutes = value.reminderOffsetMinutes)
        saved(schedule.update(event, draft, original.toString().takeIf { event.isRecurring },
            expectedOverride = existing?.revision, confirmed = confirmed))
    }

    suspend fun rescheduleFrom(slot: EventSlot, start: Long, end: Long, confirmed: FixedEventConfirmation? = null) =
        rescheduleFrom(slot.series, slot.original, start, end, confirmed, slot.seriesRevision)

    // 取消的课次在日历中不可见，但仍能用原定日期核验切分边界。
    suspend fun rescheduleFrom(series: String, original: LocalDate, start: Long, end: Long,
                               confirmed: FixedEventConfirmation? = null, expectedRevision: Long? = null) {
        val event = root(series)
        require(expectedRevision == null || expectedRevision == event.revision) { "系列已更新，请重新核对。" }
        require(event.isRecurring)
        val draft = FixedEventDraft(event.title, start, end, event.description, event.workspaceId,
            event.repeatWeekdays, event.repeatUntil, event.reminderOffsetMinutes)
        saved(schedule.update(event, draft, original.toString(), EditScope.THIS_AND_FUTURE, confirmed = confirmed))
    }

    suspend fun cancel(series: String, original: LocalDate, snapshot: EventSlot? = null) {
        val event = root(series)
        val existing = source.listOverridesIncludingDeleted().singleOrNull {
            it.seriesId == series && it.originalDate == original.toString()
        }
        snapshot?.let {
            require(it.series == series && it.original == original && it.seriesRevision == event.revision) {
                "系列已更新，请重新核对。"
            }
        }
        val expected = if (snapshot == null) existing?.revision else snapshot.overrideRevision
        if (schedule.delete(event, original.toString().takeIf { event.isRecurring }, expectedOverride = expected)) {
            changes.update { it + 1 }
        }
    }

    suspend fun occurrences(start: Long, end: Long): List<ScheduleOccurrence> =
        dao.guestRows().expandGuestRows(start, end, local)

    suspend fun between(from: LocalDate, until: LocalDate, workspace: String? = null): List<EventSlot> {
        require(from < until)
        val rows = dao.guestRows()
        val byId = rows.associateBy { it.id }
        return rows.expandGuestRows(midnight(from), midnight(until), local)
            .filter { workspace == null || it.workspaceId == workspace }.map { item ->
                val row = byId.getValue(item.eventId).copy(startsAt = item.startsAt, endsAt = item.endsAt)
                EventSlot(row, item.originalDate?.let { LocalDate.parse(it) } ?: day(item.startsAt),
                    byId.getValue(row.seriesId ?: row.id).localRevision)
            }
    }
}

/** 日程、提醒与个人时段检查均以有效课次为准，不把系列主行当作实际课次。 */
internal fun List<FixedEventEntity>.expandGuestRows(
    start: Long, end: Long, zone: LocalZone,
): List<ScheduleOccurrence> = Recurrence.expand(
    filter { it.deletedAt == null && !it.isOverride && it.hasKnownZone() }.map { it.toDomain() },
    filter { it.isOverride }.map { it.toDomain() }, start, end, zone,
)

private fun FixedEventEntity.hasKnownZone() = repeatWeekdays == null || seriesTimezone != null

private class GuestEvents(private val dao: FixedEventDao) : FixedEventDataSource {
    override suspend fun listEvents() = dao.guestRows().filter { it.deletedAt == null && it.hasKnownZone() }.map { it.toDomain() }
    override suspend fun listOverridesIncludingDeleted() = dao.guestRows().filter { it.isOverride }.map { it.toDomain() }
    override suspend fun findEventById(id: String) = dao.findById(id)?.takeIf { it.createdBy == "guest" }?.toDomain()

    override suspend fun createEvent(value: FixedEvent): FixedEvent {
        dao.insert(value.toEntity(null, System.currentTimeMillis()))
        return value
    }

    override suspend fun updateEvent(value: FixedEvent): Boolean {
        val existing = dao.findById(value.id) ?: return false
        require(existing.createdBy == "guest")
        return dao.update(value.toEntity(existing, System.currentTimeMillis())) == 1
    }

    override suspend fun deleteEventById(id: String): Boolean {
        val row = dao.findById(id) ?: return false
        require(row.createdBy == "guest")
        val now = System.currentTimeMillis()
        return dao.update(row.copy(deletedAt = now, updatedAt = now, localRevision = row.localRevision + 1)) == 1
    }

    override suspend fun truncateSeriesUntil(id: String, until: String?): Boolean {
        val current = findEventById(id) ?: return false
        return updateEvent(current.copy(repeatUntil = until, repeatWeekdays = current.repeatWeekdays.takeIf { until != null }))
    }
}
