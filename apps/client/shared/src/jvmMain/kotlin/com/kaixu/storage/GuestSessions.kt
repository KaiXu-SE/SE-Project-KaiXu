package com.kaixu.storage

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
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
    val deadlineDate: String?,
    val taskRevision: Long,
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
            // 先核对任务和原时段，再返回其他安排的明细。
            require(dao.canSchedule(taskId, editingExisting = editing != null)) { "任务不存在或不可排期" }
            if (editing != null) {
                require(editing.ownerUserId == "guest" && editing.status == "PLANNED" && !editing.isLocked)
                check(forTask(taskId).any { it == editing }) { "时段已变化，请重新打开。" }
            }
            val task = requireNotNull(database.taskDao().findById(taskId))
            val limit = task.deadlineAt ?: task.deadlineDate?.let {
                LocalDate.parse(it).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            }
            val late = limit?.takeIf { end > it }
            val conflicts = conflicts(draft)
            if (late != null || conflicts.isNotEmpty()) {
                val warning = ScheduleWarning(draft, conflicts, late, zone, task.deadlineDate, task.localRevision)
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

    private suspend fun conflicts(draft: SessionDraft): List<ScheduleConflict> {
        val events = database.fixedEventDao().overlapping(draft.start, draft.end).map {
            ScheduleConflict(ConflictKind.EVENT, it.id, it.title, it.startsAt, it.endsAt, it.localRevision)
        }
        val sessions = inRange(draft.start, draft.end).filterNot { it.id == draft.editing?.id }.map { row ->
            val title = row.taskId?.let { database.taskDao().findById(it)?.title } ?: "个人时段"
            ScheduleConflict(ConflictKind.SESSION, row.id, title, row.startsAt, row.endsAt, row.localRevision)
        }
        return (events + sessions).sortedBy { it.start }
    }

    suspend fun cancel(row: WorkSessionEntity) {
        database.useWriterConnection { connection ->
            connection.immediateTransaction {
                val now = System.currentTimeMillis()
                check(dao.cancelGuest(row.id, row.localRevision, now) == 1) { "时段已变化或不可取消" }
                database.taskSessionDao().interruptFocusSessions(row.id, now)
            }
        }
    }
}
