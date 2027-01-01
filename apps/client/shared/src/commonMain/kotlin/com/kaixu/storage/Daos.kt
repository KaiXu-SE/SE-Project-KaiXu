package com.kaixu.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Insert
    suspend fun insert(task: TaskEntity)

    @Query("SELECT * FROM tasks WHERE id = :id AND deleted_at IS NULL")
    suspend fun findById(id: String): TaskEntity?

    @Query("SELECT * FROM tasks WHERE deleted_at IS NULL ORDER BY created_at DESC, id")
    fun observe(): Flow<List<TaskEntity>>
}

@Dao
interface WorkspaceDao {
    @Query("SELECT * FROM workspaces WHERE owner_user_id = 'guest' AND status = 'ACTIVE' AND archived_at IS NULL ORDER BY name, id")
    suspend fun activeGuestSpaces(): List<WorkspaceEntity>

    @Insert
    suspend fun insert(space: WorkspaceEntity)

    @Query("SELECT * FROM workspaces WHERE id = :id")
    suspend fun findById(id: String): WorkspaceEntity?
}

@Dao
interface FixedEventDao {
    @Insert
    suspend fun insert(event: FixedEventEntity)

    @androidx.room.Update
    suspend fun update(event: FixedEventEntity): Int

    // 单次取消也占用原定日，展开系列前不能过滤掉删除记录。
    @Query("SELECT * FROM fixed_events WHERE created_by = 'guest'")
    suspend fun guestRows(): List<FixedEventEntity>

    @Query("""UPDATE fixed_events SET series_timezone = :zone, local_revision = local_revision + 1,
        updated_at = :now WHERE id = :id AND created_by = 'guest' AND deleted_at IS NULL
        AND is_override = 0 AND repeat_weekdays IS NOT NULL AND series_timezone IS NULL""")
    suspend fun confirmTimezone(id: String, zone: String, now: Long): Int

    @Query("SELECT * FROM fixed_events WHERE id = :id AND deleted_at IS NULL")
    suspend fun findById(id: String): FixedEventEntity?
}

@Dao
abstract class WorkSessionDao {
    @Query("""
        SELECT s.* FROM work_sessions s
        JOIN tasks t ON t.id = s.task_id AND t.deleted_at IS NULL
        WHERE s.owner_user_id = 'guest' AND s.deleted_at IS NULL AND s.status != 'CANCELLED'
          AND s.starts_at < :end AND s.ends_at > :start
          AND t.workspace_id = :workspace
        ORDER BY s.starts_at, s.id
    """)
    abstract suspend fun guestWorkspaceWindow(start: Long, end: Long, workspace: String): List<WorkSessionEntity>

    @Query("SELECT * FROM work_sessions WHERE task_id = :taskId AND deleted_at IS NULL ORDER BY starts_at, id")
    abstract suspend fun forTask(taskId: String): List<WorkSessionEntity>

    @Query("""SELECT * FROM work_sessions WHERE owner_user_id = :ownerId
        AND task_id = :taskId AND deleted_at IS NULL AND status != 'CANCELLED'
        ORDER BY starts_at, id""")
    abstract suspend fun listByOwnerAndTask(ownerId: String, taskId: String): List<WorkSessionEntity>

    @Query("""SELECT * FROM work_sessions WHERE owner_user_id = :ownerId
        AND deleted_at IS NULL AND status != 'CANCELLED'
        AND starts_at < :end AND ends_at > :start ORDER BY starts_at, id""")
    protected abstract suspend fun queryRange(ownerId: String, start: Long, end: Long): List<WorkSessionEntity>

    suspend fun listInRange(ownerId: String, start: Long, end: Long): List<WorkSessionEntity> {
        require(end > start)
        return queryRange(ownerId, start, end)
    }

    @Query("""SELECT EXISTS(SELECT 1 FROM tasks t WHERE t.id = :taskId
        AND t.deleted_at IS NULL AND t.status IN ('TODO', 'IN_PROGRESS')
        AND t.sync_state = 'LOCAL_ONLY' AND (t.workspace_id IS NULL OR EXISTS(
            SELECT 1 FROM workspaces w WHERE w.id = t.workspace_id
                AND (w.status = 'ACTIVE' OR (:editingExisting AND w.status = 'ARCHIVED')))))""")
    protected abstract suspend fun canSchedule(taskId: String, editingExisting: Boolean): Boolean

    @Insert
    protected abstract suspend fun insertRow(entity: WorkSessionEntity)

    @Transaction
    internal open suspend fun addGuest(id: String, taskId: String, start: Long, end: Long, confirmed: Boolean, now: Long): WorkSessionEntity {
        require(start < end)
        require(canSchedule(taskId, editingExisting = false)) { "任务不存在或不可排期" }
        val row = WorkSessionEntity(id, "guest", taskId, startsAt = start, endsAt = end, overlapConfirmed = confirmed, createdAt = now)
        insertRow(row)
        return row
    }

    @Query("""UPDATE work_sessions SET starts_at = :start, ends_at = :end,
        overlap_confirmed = :confirmed, updated_at = :now, local_revision = local_revision + 1
        WHERE id = :id AND task_id = :taskId AND local_revision = :revision
        AND owner_user_id = 'guest' AND sync_state = 'LOCAL_ONLY'
        AND status = 'PLANNED' AND deleted_at IS NULL AND is_locked = 0""")
    protected abstract suspend fun moveRow(
        id: String, taskId: String, revision: Long, start: Long, end: Long, confirmed: Boolean, now: Long,
    ): Int

    @Transaction
    internal open suspend fun moveGuest(row: WorkSessionEntity, start: Long, end: Long, confirmed: Boolean, now: Long) {
        require(start < end)
        val taskId = requireNotNull(row.taskId)
        require(canSchedule(taskId, editingExisting = true)) { "任务不可排期" }
        check(moveRow(row.id, taskId, row.localRevision, start, end, confirmed, now) == 1) { "时段已变化或不可修改" }
    }

    @Query("""UPDATE work_sessions SET status = 'CANCELLED', updated_at = :now,
        local_revision = local_revision + 1 WHERE id = :id AND local_revision = :revision
        AND owner_user_id = 'guest' AND sync_state = 'LOCAL_ONLY'
        AND status = 'PLANNED' AND deleted_at IS NULL AND is_locked = 0""")
    abstract suspend fun cancelGuest(id: String, revision: Long, now: Long): Int
}

@Dao
interface ResourceDao {
    @Query("""
        SELECT r.* FROM resources r
        JOIN resource_task_link l ON l.resource_id = r.id
        WHERE l.task_id = :taskId AND r.deleted_at IS NULL ORDER BY r.name
    """)
    suspend fun forTask(taskId: String): List<ResourceEntity>
}

@Dao
interface FocusSessionDao {
    @Query("SELECT * FROM focus_sessions WHERE id = :id")
    suspend fun findById(id: String): FocusSessionEntity?
}

@Dao
interface FocusSegmentDao {
    @Query("SELECT * FROM focus_segments WHERE session_id = :sessionId ORDER BY starts_at")
    suspend fun forSession(sessionId: String): List<FocusSegmentEntity>
}

@Dao
interface SyncDao {
    @Query("SELECT * FROM personal_estimates WHERE owner_id = :owner AND task_id = :task")
    suspend fun estimate(owner: String, task: String): PersonalEstimateEntity?

    @Query("SELECT COUNT(*) FROM sync_outbox")
    suspend fun operationCount(): Int
}

@Dao
interface WeeklyRoutineDao {
    @Query("SELECT * FROM weekly_routine_windows WHERE owner_id = :owner ORDER BY weekday, start_minute")
    suspend fun forOwner(owner: String): List<RoutineWindowEntity>
}
