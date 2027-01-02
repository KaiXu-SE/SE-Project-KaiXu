package com.kaixu.storage

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import kotlinx.coroutines.flow.combine
import java.net.URI
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

data class WorkspaceOverview(
    val tasks: List<TaskEntity>,
    val events: List<FixedEventEntity>,
    val resources: List<ResourceEntity>,
) {
    val unfinished get() = tasks.filter { it.status != "COMPLETED" }

    fun deadlines(zone: ZoneId): List<TaskEntity> = unfinished
        .filter { it.deadlineAt != null || it.deadlineDate != null }
        .sortedBy { task ->
            task.deadlineAt ?: LocalDate.parse(task.deadlineDate)
                .plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        }

    fun search(query: String) = resources.filter { it.name.contains(query.trim(), ignoreCase = true) }
}

val GuestStore.personalDirectory get() = database.workspaceDao().personalDirectory()

fun GuestStore.overview(id: String) = combine(
    personalDirectory,
    database.workspaceDao().observeTasks(id),
    database.workspaceDao().observeEvents(id),
    database.resourceDao().observePersonal(id),
) { directory, tasks, events, resources ->
    if (directory.any { it.id == id }) WorkspaceOverview(tasks, events, resources) else null
}

private suspend fun GuestStore.activeWorkspace(id: String): WorkspaceEntity {
    val workspace = database.workspaceDao().findById(id)
    check(workspace != null && workspace.status == "ACTIVE" && workspace.ownerUserId == "guest" &&
        workspace.visibility == "PERSONAL" && workspace.syncState == "LOCAL_ONLY" &&
        workspace.kind in setOf("COURSE", "PROJECT")
    ) { "工作区不可写，请重新打开" }
    return workspace
}

/** 新建仅限项目，已有课程或项目可改名。保留已归档课程的既有关系。 */
suspend fun GuestStore.saveWorkspace(
    name: String, description: String, courseId: String?, original: WorkspaceEntity? = null,
): String = database.useWriterConnection { connection ->
    connection.immediateTransaction {
        val title = name.trim()
        require(title.isNotEmpty()) { "请输入工作区名称" }
        val detail = description.trim().ifEmpty { null }
        val current = original?.let { activeWorkspace(it.id) }
        if (courseId != null) {
            require(current == null || current.kind == "PROJECT")
            if (current?.linkedCourseId != courseId) {
                require(activeWorkspace(courseId).kind == "COURSE") { "请选择已有课程" }
            }
        }
        val dao = database.workspaceDao()
        val now = System.currentTimeMillis()
        if (original == null) {
            val id = UUID.randomUUID().toString()
            dao.insertProject(WorkspaceEntity(
                id, "guest", "PROJECT", title, detail, linkedCourseId = courseId, createdAt = now,
            ))
            id
        } else {
            check(dao.editPersonal(original.id, original.localRevision, title, detail, courseId, now) == 1)
            original.id
        }
    }
}

suspend fun GuestStore.setArchived(workspace: WorkspaceEntity, archive: Boolean) {
    val now = System.currentTimeMillis()
    val previous = if (archive) "ACTIVE" else "ARCHIVED"
    val next = if (archive) "ARCHIVED" else "ACTIVE"
    check(database.workspaceDao().setArchiveState(
        workspace.id, workspace.localRevision, previous, next, now.takeIf { archive }, now,
    ) == 1) { "工作区已变化，请重新打开" }
}

fun isResourceLink(value: String): Boolean {
    val uri = runCatching { URI(value) }.getOrNull() ?: return false
    return uri.scheme?.lowercase() in setOf("https", "http") && !uri.host.isNullOrBlank() &&
        uri.userInfo == null && uri.port in -1..65535
}

suspend fun GuestStore.saveResource(
    workspaceId: String, name: String, kind: String, content: String, description: String,
    original: ResourceEntity? = null,
) {
    val title = name.trim()
    val value = content.trim()
    val detail = description.trim().ifEmpty { null }
    require(title.isNotEmpty() && value.isNotEmpty()) { "请填写资料名称和内容" }
    require(kind == "LINK" || kind == "TEXT")
    val url = value.takeIf { kind == "LINK" }
    val text = value.takeIf { kind == "TEXT" }
    if (url != null) {
        require(isResourceLink(url)) { "请输入有效的 HTTP 或 HTTPS 链接" }
    }
    database.useWriterConnection { connection ->
        connection.immediateTransaction {
            activeWorkspace(workspaceId)
            val now = System.currentTimeMillis()
            val dao = database.resourceDao()
            if (original == null) {
                dao.insertPersonal(ResourceEntity(
                    UUID.randomUUID().toString(), workspaceId, title, kind,
                    url = url, textContent = text, description = detail, createdAt = now,
                ))
            } else {
                check(dao.editPersonal(
                    original.id, workspaceId, original.localRevision, kind, title, detail, url, text, now,
                ) == 1) { "资料已变化，请重新打开" }
            }
        }
    }
}
