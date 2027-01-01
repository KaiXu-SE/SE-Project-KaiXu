package com.kaixu.storage

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

// 跨平台使用稳定的文本标识。时间点为 Unix 毫秒，纯日期为 ISO 日期字符串。

@Entity(
    tableName = "workspaces",
    foreignKeys = [
        ForeignKey(WorkspaceEntity::class, ["id"], ["linked_course_id"], onDelete = ForeignKey.NO_ACTION),
    ],
    indices = [Index(value = ["owner_user_id", "kind", "name"], unique = true), Index(value = ["linked_course_id"])],
)
data class WorkspaceEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "owner_user_id") val ownerUserId: String,
    val kind: String,
    val name: String,
    val description: String? = null,
    val visibility: String = "PERSONAL",
    @ColumnInfo(name = "linked_course_id") val linkedCourseId: String? = null,
    val status: String = "ACTIVE",
    @ColumnInfo(name = "archived_at") val archivedAt: Long? = null,
    @ColumnInfo(name = "course_relation_state", defaultValue = "'NONE'") val courseRelationState: String = "NONE",
    @ColumnInfo(name = "detail_code") val detailCode: String? = null,
    @ColumnInfo(name = "detail_teacher") val detailTeacher: String? = null,
    @ColumnInfo(name = "detail_credits") val detailCredits: String? = null,
    @ColumnInfo(name = "detail_term") val detailTerm: String? = null,
    @ColumnInfo(name = "detail_classroom") val detailClassroom: String? = null,
    @ColumnInfo(name = "detail_assessment") val detailAssessment: String? = null,
    @ColumnInfo(name = "detail_lead") val detailLead: String? = null,
    @ColumnInfo(name = "detail_phase") val detailPhase: String? = null,
    @ColumnInfo(name = "detail_deliverable") val detailDeliverable: String? = null,
    @ColumnInfo(name = "detail_start") val detailStart: String? = null,
    @ColumnInfo(name = "detail_deadline") val detailDeadline: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = createdAt,
    @ColumnInfo(name = "updated_by") val updatedBy: String = "guest",
    @ColumnInfo(name = "server_version") val serverVersion: Long? = null,
    @ColumnInfo(name = "local_revision") val localRevision: Long = 1,
    @ColumnInfo(name = "sync_state") val syncState: String = "LOCAL_ONLY",
)

@Entity(
    tableName = "tasks",
    indices = [
        Index(value = ["workspace_id", "status"]),
        Index(value = ["assignee_user_id", "status"]),
    ],
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String? = null,
    @ColumnInfo(name = "workspace_id") val workspaceId: String? = null,
    @ColumnInfo(name = "created_by") val createdBy: String = "guest",
    @ColumnInfo(name = "assignee_user_id") val assigneeUserId: String? = null,
    val status: String = "TODO",
    val priority: String = "NORMAL",
    @ColumnInfo(name = "deadline_date") val deadlineDate: String? = null,
    @ColumnInfo(name = "deadline_at") val deadlineAt: Long? = null,
    @ColumnInfo(name = "estimated_minutes") val estimatedMinutes: Int? = null,
    @ColumnInfo(name = "blocked_note") val blockedNote: String? = null,
    @ColumnInfo(name = "completed_at") val completedAt: Long? = null,
    @ColumnInfo(name = "source_excerpt") val sourceExcerpt: String? = null,
    @ColumnInfo(name = "source_url") val sourceUrl: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "updated_by") val updatedBy: String = "guest",
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "server_version") val serverVersion: Long? = null,
    @ColumnInfo(name = "local_revision") val localRevision: Long = 1,
    @ColumnInfo(name = "sync_state") val syncState: String = "LOCAL_ONLY",
    @ColumnInfo(name = "stages_json") val stagesJson: String? = null,
)

@Entity(
    tableName = "fixed_events",
    indices = [
        Index(value = ["workspace_id", "starts_at"]),
        Index(value = ["created_by", "starts_at"]),
        Index(value = ["series_id", "original_date"], unique = true),
    ],
)
data class FixedEventEntity(
    @PrimaryKey val id: String,
    val title: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String? = null,
    val description: String? = null,
    @ColumnInfo(name = "created_by") val createdBy: String = "guest",
    @ColumnInfo(name = "starts_at") val startsAt: Long,
    @ColumnInfo(name = "ends_at") val endsAt: Long,
    @ColumnInfo(name = "series_timezone") val seriesTimezone: String? = null,
    @ColumnInfo(name = "series_id") val seriesId: String? = null,
    @ColumnInfo(name = "original_date") val originalDate: String? = null,
    @ColumnInfo(name = "local_notes") val localNotes: String? = null,
    @ColumnInfo(name = "is_override") val isOverride: Boolean = false,
    @ColumnInfo(name = "repeat_weekdays") val repeatWeekdays: String? = null,
    @ColumnInfo(name = "repeat_until") val repeatUntil: String? = null,
    @ColumnInfo(name = "reminder_offset_minutes") val reminderOffsetMinutes: Int? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = createdAt,
    @ColumnInfo(name = "updated_by") val updatedBy: String = "guest",
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "server_version") val serverVersion: Long? = null,
    @ColumnInfo(name = "local_revision") val localRevision: Long = 1,
    @ColumnInfo(name = "sync_state") val syncState: String = "LOCAL_ONLY",
)

@Entity(
    tableName = "work_sessions",
    foreignKeys = [
        ForeignKey(TaskEntity::class, ["id"], ["task_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index(value = ["owner_user_id", "starts_at"]), Index(value = ["task_id"])],
)
data class WorkSessionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "owner_user_id") val ownerUserId: String,
    @ColumnInfo(name = "task_id") val taskId: String? = null,
    @ColumnInfo(name = "stage_id") val stageId: String? = null,
    @ColumnInfo(name = "starts_at") val startsAt: Long,
    @ColumnInfo(name = "ends_at") val endsAt: Long,
    val note: String? = null,
    @ColumnInfo(name = "local_notes") val localNotes: String? = null,
    val status: String = "PLANNED",
    @ColumnInfo(name = "is_locked") val isLocked: Boolean = false,
    @ColumnInfo(name = "detached_at") val detachedAt: Long? = null,
    @ColumnInfo(name = "detach_reason") val detachReason: String? = null,
    @ColumnInfo(name = "focus_target_seconds") val focusTargetSeconds: Int? = null,
    @ColumnInfo(name = "overlap_confirmed") val overlapConfirmed: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = createdAt,
    @ColumnInfo(name = "updated_by") val updatedBy: String = "guest",
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "server_version") val serverVersion: Long? = null,
    @ColumnInfo(name = "local_revision") val localRevision: Long = 1,
    @ColumnInfo(name = "sync_state") val syncState: String = "LOCAL_ONLY",
)

@Entity(
    tableName = "work_session_milestones",
    primaryKeys = ["session_id", "target_kind", "target_id"],
    foreignKeys = [
        ForeignKey(WorkSessionEntity::class, ["id"], ["session_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(TaskEntity::class, ["id"], ["task_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [
        Index(value = ["session_id", "sort_order"]),
        Index(value = ["task_id", "target_kind", "target_id"]),
    ],
)
data class WorkSessionMilestoneEntity(
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "task_id") val taskId: String,
    @ColumnInfo(name = "target_kind") val targetKind: String,
    @ColumnInfo(name = "target_id") val targetId: String,
    @ColumnInfo(name = "sort_order", defaultValue = "0") val sortOrder: Int,
    @ColumnInfo(name = "created_at") val createdAt: Long,
)

@Entity(
    tableName = "resources",
    foreignKeys = [
        ForeignKey(WorkspaceEntity::class, ["id"], ["workspace_id"]),
    ],
    indices = [Index(value = ["workspace_id", "created_at"])],
)
data class ResourceEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "workspace_id") val workspaceId: String,
    val name: String,
    val kind: String,
    val url: String? = null,
    @ColumnInfo(name = "text_content") val textContent: String? = null,
    @ColumnInfo(name = "file_name") val fileName: String? = null,
    @ColumnInfo(name = "file_bytes") val fileBytes: Long? = null,
    @ColumnInfo(name = "file_sha256") val fileSha256: String? = null,
    val description: String? = null,
    @ColumnInfo(name = "created_by") val createdBy: String = "guest",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = createdAt,
    @ColumnInfo(name = "updated_by") val updatedBy: String = "guest",
    @ColumnInfo(name = "deleted_at") val deletedAt: Long? = null,
    @ColumnInfo(name = "server_version") val serverVersion: Long? = null,
    @ColumnInfo(name = "local_revision") val localRevision: Long = 1,
    @ColumnInfo(name = "sync_state") val syncState: String = "LOCAL_ONLY",
)

@Entity(
    tableName = "resource_task_link",
    primaryKeys = ["task_id", "resource_id"],
    foreignKeys = [
        ForeignKey(TaskEntity::class, ["id"], ["task_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ResourceEntity::class, ["id"], ["resource_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["resource_id"])],
)
data class ResourceTaskLink(
    @ColumnInfo(name = "task_id") val taskId: String,
    @ColumnInfo(name = "resource_id") val resourceId: String,
)

@Entity(
    tableName = "resource_event_link",
    primaryKeys = ["event_id", "file_id"],
    foreignKeys = [
        ForeignKey(FixedEventEntity::class, ["id"], ["event_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ResourceEntity::class, ["id"], ["resource_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["file_id"]), Index(value = ["resource_id"])],
)
data class ResourceEventLink(
    @ColumnInfo(name = "event_id") val eventId: String,
    @ColumnInfo(name = "file_id") val fileId: String,
    @ColumnInfo(name = "resource_id") val resourceId: String? = null,
    @ColumnInfo(name = "private_name") val privateName: String? = null,
)

@Entity(
    tableName = "focus_sessions",
    foreignKeys = [
        ForeignKey(WorkSessionEntity::class, ["id"], ["work_session_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index(value = ["work_session_id"]), Index(value = ["owner_user_id", "status"])],
)
data class FocusSessionEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "owner_user_id") val ownerUserId: String,
    @ColumnInfo(name = "work_session_id") val workSessionId: String,
    val status: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long? = null,
    val feedback: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = startedAt,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = createdAt,
)

@Entity(
    tableName = "focus_segments",
    foreignKeys = [
        ForeignKey(FocusSessionEntity::class, ["id"], ["session_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [
        Index(value = ["session_id", "client_segment_id"], unique = true),
        Index(value = ["session_id", "starts_at"]),
    ],
)
data class FocusSegmentEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "client_segment_id") val clientSegmentId: String,
    @ColumnInfo(name = "starts_at") val startsAt: Long,
    @ColumnInfo(name = "ends_at") val endsAt: Long,
    val mode: String,
)

@Entity(
    tableName = "personal_estimates",
    primaryKeys = ["owner_id", "task_id"],
)
data class PersonalEstimateEntity(
    @ColumnInfo(name = "owner_id") val ownerId: String,
    @ColumnInfo(name = "task_id") val taskId: String,
    val minutes: Int? = null,
    val revision: Long = 0,
    val state: String = "LOCAL_ONLY",
    val version: Long? = null,
    val remoteMinutes: Int? = null,
    val remoteVersion: Long? = null,
)

@Entity(
    tableName = "sync_outbox",
    indices = [
        Index(value = ["status", "created_at"]),
        Index(value = ["entity_type", "entity_id"]),
        Index(value = ["scope_key"]),
    ],
)
data class SyncOutboxEntity(
    @PrimaryKey @ColumnInfo(name = "operation_id") val operationId: String,
    @ColumnInfo(name = "scope_key") val scopeKey: String,
    @ColumnInfo(name = "entity_type") val entityType: String,
    @ColumnInfo(name = "entity_id") val entityId: String,
    @ColumnInfo(name = "operation_type") val operationType: String,
    @ColumnInfo(name = "base_version") val baseVersion: Long? = null,
    @ColumnInfo(name = "local_revision") val localRevision: Long,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "depends_on_json", defaultValue = "'[]'") val dependsOnJson: String = "[]",
    @ColumnInfo(defaultValue = "'PENDING'") val status: String = "PENDING",
    @ColumnInfo(defaultValue = "0") val attempts: Int = 0,
    @ColumnInfo(name = "last_error_code") val lastErrorCode: String? = null,
    @ColumnInfo(name = "base_payload_json") val basePayloadJson: String? = null,
    @ColumnInfo(name = "server_payload_json") val serverPayloadJson: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long = createdAt,
)

@Entity(
    tableName = "sync_scope_state",
)
data class SyncScopeStateEntity(
    @PrimaryKey @ColumnInfo(name = "scope_key") val scopeKey: String,
    val revision: String,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "weekly_routine_windows",
    primaryKeys = ["owner_id", "weekday", "start_minute"],
)
data class RoutineWindowEntity(
    @ColumnInfo(name = "owner_id") val ownerId: String,
    val weekday: Int,
    @ColumnInfo(name = "start_minute") val startMinute: Int,
    @ColumnInfo(name = "end_minute") val endMinute: Int,
)
