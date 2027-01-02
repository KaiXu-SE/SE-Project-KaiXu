package com.kaixu.storage

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert

@Dao
abstract class TaskSessionDao {
    @Update
    abstract suspend fun updateTask(task: TaskEntity): Int

    @Update
    abstract suspend fun updateSlot(slot: WorkSessionEntity): Int

    @Upsert
    abstract suspend fun saveEstimate(value: PersonalEstimateEntity)

    @Query("""DELETE FROM work_session_milestones WHERE session_id IN
        (SELECT id FROM work_sessions WHERE task_id = :id AND owner_user_id = 'guest'
        AND sync_state = 'LOCAL_ONLY')""")
    protected abstract suspend fun clearTargets(id: String)

    @Query("DELETE FROM resource_task_link WHERE task_id = :id")
    protected abstract suspend fun detachResources(id: String)

    @Query("UPDATE work_sessions SET task_id = NULL, stage_id = NULL, detached_at = :at, detach_reason = 'TASK_DELETED', updated_at = :at, local_revision = local_revision + 1 WHERE task_id = :id AND owner_user_id = 'guest' AND sync_state = 'LOCAL_ONLY'")
    protected abstract suspend fun detachSessions(id: String, at: Long)

    @Query("DELETE FROM personal_estimates WHERE task_id = :id AND owner_id = 'guest'")
    protected abstract suspend fun forgetEstimate(id: String)

    @Query("""UPDATE focus_sessions SET status = 'INTERRUPTED',
        ended_at = MAX(:at, started_at, COALESCE((SELECT MAX(ends_at) FROM focus_segments WHERE session_id = focus_sessions.id), started_at)),
        updated_at = :at WHERE owner_user_id = 'guest' AND status IN ('ACTIVE','PAUSED')
        AND work_session_id IN (SELECT id FROM work_sessions WHERE task_id = :id AND owner_user_id = 'guest' AND sync_state = 'LOCAL_ONLY')""")
    protected abstract suspend fun interruptTaskFocus(id: String, at: Long)

    @Query("""UPDATE focus_sessions SET status = 'INTERRUPTED',
        ended_at = MAX(:at, started_at, COALESCE((SELECT MAX(ends_at) FROM focus_segments WHERE session_id = focus_sessions.id), started_at)),
        updated_at = :at WHERE owner_user_id = 'guest' AND work_session_id = :id AND status IN ('ACTIVE','PAUSED')""")
    abstract suspend fun interruptFocusSessions(id: String, at: Long)

    @Query("""SELECT f.* FROM focus_sessions f JOIN work_sessions w ON w.id = f.work_session_id
        WHERE f.owner_user_id = 'guest' AND w.owner_user_id = 'guest' AND w.task_id = :id
        AND f.status IN ('ACTIVE','PAUSED') AND w.deleted_at IS NULL LIMIT 1""")
    abstract suspend fun openFocus(id: String): FocusSessionEntity?

    @Transaction
    open suspend fun detachTask(id: String, at: Long) {
        interruptTaskFocus(id, at)
        clearTargets(id)
        detachSessions(id, at)
        forgetEstimate(id)
        detachResources(id)
    }
}
