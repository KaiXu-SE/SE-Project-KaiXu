package com.kaixu.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.serialization.json.*

enum class TargetKind { STAGE, STEP }

data class MilestoneTarget(val kind: TargetKind, val id: String)

@Dao
abstract class WorkSessionMilestoneDao {
    @Query("""
        SELECT * FROM work_session_milestones WHERE session_id = :sessionId
        ORDER BY sort_order, target_kind, target_id
    """)
    abstract suspend fun forSession(sessionId: String): List<WorkSessionMilestoneEntity>

    @Query("""
        SELECT t.* FROM tasks t JOIN work_sessions s ON t.id = s.task_id
        WHERE s.id = :sessionId AND s.deleted_at IS NULL AND t.deleted_at IS NULL
    """)
    protected abstract suspend fun activeTask(sessionId: String): TaskEntity?

    @Query("DELETE FROM work_session_milestones WHERE session_id = :sessionId")
    protected abstract suspend fun clear(sessionId: String)

    @Insert
    protected abstract suspend fun insert(rows: List<WorkSessionMilestoneEntity>)

    @Query("""
        UPDATE work_sessions SET stage_id = :stageId, updated_at = :now,
            local_revision = local_revision + 1
        WHERE id = :sessionId AND task_id = :taskId AND deleted_at IS NULL AND sync_state = 'LOCAL_ONLY'
    """)
    protected abstract suspend fun updateGuestSession(
        sessionId: String, taskId: String, stageId: String?, now: Long,
    ): Int

    // 由时段反查任务，避免调用方把其他任务的阶段写进当前时段。
    @Transaction
    open suspend fun bindGuestTargets(sessionId: String, targets: List<MilestoneTarget>, now: Long) {
        val task = requireNotNull(activeTask(sessionId)) { "时段未关联有效任务" }
        require(targets.distinct().size == targets.size) { "时段关联不能重复" }
        if (targets.isNotEmpty()) {
            val allowed = task.availableTargets()
            require(targets.all { it in allowed }) { "阶段或步骤不属于当前任务" }
        }
        val previous = forSession(sessionId).associateBy { it.targetKind to it.targetId }
        val rows = targets.mapIndexed { position, target ->
            val old = previous[target.kind.name to target.id]
            WorkSessionMilestoneEntity(
                sessionId, task.id, target.kind.name, target.id, position, old?.createdAt ?: now,
            )
        }
        // 单阶段字段只投影唯一的阶段。多阶段归属以有序关联表为准。
        val stageId = targets.singleOrNull { it.kind == TargetKind.STAGE }?.id
        check(updateGuestSession(sessionId, task.id, stageId, now) == 1) { "访客时段不可写" }
        clear(sessionId)
        if (rows.isNotEmpty()) insert(rows)
    }
}

private fun TaskEntity.availableTargets(): Set<MilestoneTarget> = buildSet {
    fun record(kind: TargetKind, value: JsonElement) {
        val id = value.jsonObject.getValue("id").jsonPrimitive
        require(id.isString && id.content.isNotBlank() && add(MilestoneTarget(kind, id.content))) {
            "阶段和步骤需要有效且唯一的标识"
        }
    }
    val stages = Json.parseToJsonElement(stagesJson ?: "[]").jsonArray
    for (stage in stages) {
        record(TargetKind.STAGE, stage)
        stage.jsonObject["steps"]?.jsonArray?.forEach { record(TargetKind.STEP, it) }
    }
}
