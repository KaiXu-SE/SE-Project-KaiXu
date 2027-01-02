package com.kaixu.storage

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.kaixu.storage.CompleteTaskResult.Completed
import com.kaixu.storage.CompleteTaskResult.NeedsFutureSessionDecision

class EstimateChanged(val latest: PersonalEstimateEntity?) : IllegalStateException("个人估时已更新")

class GuestTaskActions internal constructor(
    private val db: KaiXuDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.taskSessionDao()

    private suspend fun <T> withTask(
        task: TaskEntity,
        refresh: Boolean = false,
        action: suspend TaskEntity.(Long) -> T,
    ): T =
        db.useWriterConnection { connection ->
            connection.immediateTransaction {
                val latest = checkNotNull(db.taskDao().findById(task.id)) { "任务不存在或已删除" }
                check(refresh || latest == task) { "任务已变化，请重新打开。" }
                require(latest.createdBy == "guest" && latest.syncState == "LOCAL_ONLY")
                latest.workspaceId?.let {
                    val space = requireNotNull(db.workspaceDao().findById(it))
                    require(space.ownerUserId == "guest" && space.visibility == "PERSONAL" && space.status == "ACTIVE")
                }
                latest.action(clock())
            }
        }

    suspend fun preview(task: TaskEntity): NeedsFutureSessionDecision =
        decide(task, null, null) as NeedsFutureSessionDecision

    suspend fun complete(reviewed: NeedsFutureSessionDecision, policy: FutureSessionPolicy) =
        decide(reviewed.task, policy, reviewed)

    private suspend fun decide(
        task: TaskEntity,
        policy: FutureSessionPolicy?,
        reviewed: NeedsFutureSessionDecision?,
    ): CompleteTaskResult =
        withTask(task, refresh = true) { nowMillis ->
            val current = this
            if (current.status == "COMPLETED" && reviewed != null) return@withTask Completed(current)
            require(current.status == "TODO" || current.status == "IN_PROGRESS")
            val sessions = db.workSessionDao().listByOwnerAndTask("guest", current.id)
            val focus = dao.openFocus(current.id)?.takeIf { timer -> sessions.any { it.id == timer.workSessionId } }
            val running = sessions.filter {
                it.status == "PLANNED" && it.startsAt < nowMillis && nowMillis < it.endsAt
            }
            val futureSessions = sessions
                .filter { it.ownerUserId == "guest" && it.taskId == current.id &&
                    it.status == "PLANNED" && it.startsAt >= nowMillis }
                .sortedWith(compareBy({ it.startsAt }, { it.id }))
            // 包括弹窗打开期间新增、改期、取消或刚刚开始的时段。旧选择不能作用到新的范围。
            val changed = reviewed != null && (reviewed.task != current ||
                reviewed.running != running ||
                reviewed.futureSessions != futureSessions || reviewed.focus != focus)
            if (changed || reviewed == null || policy == null) {
                return@withTask NeedsFutureSessionDecision(
                    task = current,
                    running = running,
                    futureSessions = futureSessions,
                    focus = focus,
                    refreshed = changed,
                )
            }
            val cancelling = policy == FutureSessionPolicy.CANCEL_FUTURE
            for (slot in running + if (cancelling) futureSessions else emptyList()) {
                require(slot.syncState == "LOCAL_ONLY")
                val changedSlot = if (slot.startsAt < nowMillis) {
                    slot.copy(endsAt = nowMillis)
                } else {
                    dao.interruptFocusSessions(slot.id, nowMillis)
                    slot.copy(status = "CANCELLED")
                }
                check(dao.updateSlot(changedSlot.copy(updatedAt = nowMillis, localRevision = slot.localRevision + 1)) == 1)
            }
            val completedTask = update(current.copy(status = "COMPLETED", completedAt = nowMillis), nowMillis)
            if (cancelling) {
                Completed(completedTask, shortenedCount = running.size, cancelledFutureCount = futureSessions.size)
            } else {
                Completed(completedTask, shortenedCount = running.size, retainedFutureCount = futureSessions.size)
            }
        }

    suspend fun restore(task: TaskEntity) = withTask(task) { now ->
        require(task.status == "COMPLETED")
        update(task.copy(status = "TODO", completedAt = null), now)
    }

    suspend fun estimate(task: TaskEntity) = withTask(task) { db.syncDao().estimate("guest", task.id) }

    suspend fun saveEstimate(task: TaskEntity, minutes: Int?, previous: PersonalEstimateEntity?) = withTask(task) {
        require(minutes == null || minutes in 0..100_000)
        require(task.status == "TODO" || task.status == "IN_PROGRESS")
        val old = db.syncDao().estimate("guest", task.id)
        if (old != previous) throw EstimateChanged(old)
        require(old != null || minutes != null)
        val current = old ?: PersonalEstimateEntity("guest", task.id)
        require(current.state == "LOCAL_ONLY")
        if (current.minutes == minutes) return@withTask
        val revision = current.revision + 1
        dao.saveEstimate(current.copy(minutes = minutes, revision = revision))
    }

    suspend fun delete(task: TaskEntity) = withTask(task) { now ->
        dao.detachTask(task.id, now)
        update(task.copy(deletedAt = now, title = "", description = null, sourceExcerpt = null,
            sourceUrl = null, stagesJson = null, blockedNote = null), now)
        Unit
    }

    private suspend fun update(task: TaskEntity, now: Long): TaskEntity {
        val next = task.copy(updatedAt = now, localRevision = task.localRevision + 1)
        check(dao.updateTask(next) == 1)
        return next
    }
}
