package com.kaixu.storage

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.io.path.createTempDirectory
import kotlin.test.*

class GuestCoursesTest {
    private val root = createTempDirectory("courses")
    private val file = root.resolve("courses.db")

    @AfterTest fun cleanup() {
        assertTrue(root.toFile().deleteRecursively())
    }

    @Test fun persistsCoursesAndOpensOriginalTask() = runBlocking {
        val (course, task) = GuestStore.open(file).use { store ->
            assertFailsWith<IllegalArgumentException> { store.createCourse("  ", "保留简介") }
            assertTrue(store.courses.first().isEmpty())
            val a = store.createCourse(" 软件工程 ", " 甲班 ")
            val b = store.createCourse("课程乙", "")
            store.addTask("实验")
            store.addTask("实验", b.id)
            a to store.addTask("实验", a.id)
        }
        GuestStore.open(file).use { store ->
            val saved = store.courses.first().single { it.id == course.id }
            assertEquals("软件工程", saved.name)
            assertEquals("甲班", saved.description)
            val all = store.tasks.first()
            assertEquals(3, all.size)
            val inCourse = all.single { CourseFilter(saved.id).matches(it) }
            assertSame(all.single { it.id == task.id }, inCourse)
            assertEquals(task, inCourse)
            assertFailsWith<IllegalArgumentException> { store.renameCourseTask(task, " ") }
            store.renameCourseTask(inCourse, "实验（终稿）")
            assertFailsWith<IllegalStateException> { store.renameCourseTask(task, "旧值") }
            assertEquals("实验（终稿）", store.tasks.first().single { it.id == task.id }.title)
            assertEquals(3, store.tasks.first().size)
            assertEquals(0, store.database.syncDao().operationCount())
        }
    }

    @Test fun rejectsStaleOrForeignCourseBeforeTaskInsert() = runBlocking {
        GuestStore.open(file).use { store ->
            val a = store.createCourse("本学期", "")
            val unavailable = listOf(
                a.copy(id = "inactive", name = "已结束", status = "ARCHIVED"),
                a.copy(id = "foreign", name = "不属于我", ownerUserId = "other"),
                a.copy(id = "project", name = "项目", kind = "PROJECT"),
                a.copy(id = "shared", name = "共享", visibility = "SHARED"),
            )
            unavailable.forEach { store.database.workspaceDao().insertCourse(it) }
            for (id in unavailable.map { it.id } + "missing") {
                assertFailsWith<IllegalStateException> { store.addTask("不得新增", id) }
            }
            assertEquals(listOf(a), store.courses.first())
            assertTrue(store.tasks.first().isEmpty())
        }
    }

    @Test fun combinesStatusDateAndScopeWithImmediateSwitch() {
        val day = LocalDate.parse("2027-01-02")
        val filter = CourseFilter("a", "TODO", day)
        val row = TaskEntity("t", "同名", workspaceId = "a", createdAt = 0, updatedAt = 0)
        assertFalse(filter.matches(row))
        val dated = row.copy(deadlineDate = day.toString())
        assertTrue(filter.matches(dated))
        assertFalse(filter.matches(dated.copy(status = "COMPLETED")))
        assertFalse(filter.matches(dated.copy(workspaceId = null)))
        assertFalse(filter.copy(courseId = "b").matches(dated))
        assertFalse(CourseFilter().matches(dated.copy(deletedAt = 1)))
        val instant = row.copy(deadlineAt = Instant.parse("2027-01-01T16:00:00Z").toEpochMilli())
        assertTrue(filter.matches(instant, ZoneId.of("Asia/Shanghai")))
        assertFalse(filter.matches(instant, ZoneId.of("UTC")))
    }
}
