package com.kaixu.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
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
    @Query("SELECT * FROM workspaces WHERE id = :id")
    suspend fun findById(id: String): WorkspaceEntity?
}

@Dao
interface FixedEventDao {
    @Query("SELECT * FROM fixed_events WHERE id = :id AND deleted_at IS NULL")
    suspend fun findById(id: String): FixedEventEntity?
}

@Dao
interface WorkSessionDao {
    @Query("SELECT * FROM work_sessions WHERE task_id = :taskId AND deleted_at IS NULL ORDER BY starts_at, id")
    suspend fun forTask(taskId: String): List<WorkSessionEntity>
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
