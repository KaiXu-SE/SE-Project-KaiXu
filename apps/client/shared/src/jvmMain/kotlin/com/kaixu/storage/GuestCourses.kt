package com.kaixu.storage

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

suspend fun GuestStore.createCourse(name: String, description: String): WorkspaceEntity {
    val title = name.trim()
    require(title.isNotEmpty()) { "课程名称不能为空" }
    val course = WorkspaceEntity(
        id = UUID.randomUUID().toString(), ownerUserId = "guest", kind = "COURSE",
        name = title, description = description.trim().ifEmpty { null },
        createdAt = System.currentTimeMillis(),
    )
    database.workspaceDao().insertCourse(course)
    return course
}

internal suspend fun GuestStore.insertCourseTask(task: TaskEntity, courseId: String) {
    database.useWriterConnection { connection ->
        connection.immediateTransaction {
            val course = database.workspaceDao().findById(courseId)
            check(course != null && course.kind == "COURSE" && course.status == "ACTIVE" &&
                course.ownerUserId == "guest" && course.visibility == "PERSONAL" &&
                course.syncState == "LOCAL_ONLY" && task.workspaceId == course.id
            ) { "课程已不可用" }
            database.taskDao().insert(task)
        }
    }
}

suspend fun GuestStore.renameCourseTask(original: TaskEntity, input: String) {
    val title = input.trim()
    require(title.length in 1..120)
    check(database.taskDao().renameCourseTask(
        original.id, original.localRevision, title, System.currentTimeMillis(),
    ) == 1) { "记录已变化或无法修改，请重新打开" }
}

/** 仅按稳定标识与当前视图条件筛选，不复制、写回或缓存任务。 */
data class CourseFilter(
    val courseId: String? = null,
    val status: String? = null,
    val due: LocalDate? = null,
) {
    fun matches(task: TaskEntity, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        if (task.deletedAt != null || (courseId != null && task.workspaceId != courseId)) return false
        if (status != null && task.status != status) return false
        if (due == null) return true
        val day = task.deadlineAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        return if (day != null) day == due else task.deadlineDate == due.toString()
    }
}
