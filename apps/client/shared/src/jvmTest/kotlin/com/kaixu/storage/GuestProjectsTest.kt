package com.kaixu.storage

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.time.ZoneId
import kotlin.io.path.createTempDirectory
import kotlin.test.*

class GuestProjectsTest {
    private val root = createTempDirectory("projects")
    private val file = root.resolve("test.db")
    private val course = WorkspaceEntity("c", "guest", "COURSE", "课程", createdAt = 1)

    @AfterTest fun cleanup() {
        assertTrue(root.toFile().deleteRecursively())
    }

    @Test fun linkedAndIndependentProjectsSurviveRestart() = runBlocking {
        val (p, q) = GuestStore.open(file).use { store ->
            store.database.workspaceDao().insertProject(course)
            val p = store.saveWorkspace(" 项目甲 ", " 示例 ", course.id)
            val q = store.saveWorkspace("项目乙", "", null)
            assertFailsWith<IllegalArgumentException> { store.saveWorkspace("错误关联", "", p) }
            assertFailsWith<IllegalArgumentException> { store.saveWorkspace("  ", "", null) }
            store.setArchived(course, true)
            assertFailsWith<IllegalStateException> { store.saveWorkspace("已归档", "", course.id) }
            p to q
        }
        GuestStore.open(file).use { store ->
            val all = store.personalDirectory.first().associateBy { it.id }
            assertEquals(3, all.size)
            val original = all.getValue(p)
            assertEquals("项目甲", original.name)
            assertEquals("示例", original.description)
            assertEquals(course.id, original.linkedCourseId)
            assertEquals("ACTIVE", original.status)
            assertNull(all.getValue(q).linkedCourseId)
            store.saveWorkspace("甲组", "", course.id, original)
            assertFailsWith<IllegalStateException> { store.saveWorkspace("旧版", "", null, original) }
            store.setArchived(all.getValue(course.id), false)
            assertEquals("甲组", store.personalDirectory.first().single { it.id == p }.name)
        }
    }

    @Test fun savedResourcesValidateAndStayInTheirWorkspace() = runBlocking {
        val p = GuestStore.open(file).use { store ->
            val id = store.saveWorkspace("甲", "", null)
            val q = store.saveWorkspace("乙", "", null)
            for (bad in listOf("", "file:///demo", "https://example.invalid:99999", "https://", "https://name@example.invalid/a", "abc")) {
                assertFailsWith<IllegalArgumentException> { store.saveResource(id, "网址", "LINK", bad, "") }
            }
            store.saveResource(id, "网址", "LINK", "https://example.invalid/a", "阅读")
            store.saveResource(id, "笔记", "TEXT", "要点", "")
            store.saveResource(q, "笔记", "TEXT", "其他", "")
            val note = store.overview(id).first()!!.search("笔").single()
            assertFailsWith<IllegalStateException> { store.saveResource(q, "笔记", "TEXT", "错误", "", note) }
            store.saveResource(id, "讲义", "TEXT", "新内容", "说明", note)
            assertFailsWith<IllegalStateException> { store.saveResource(id, "覆盖", "TEXT", "旧内容", "", note) }
            id
        }
        GuestStore.open(file).use { store ->
            val view = store.overview(p).first()!!
            assertEquals(2, view.resources.size)
            assertEquals("新内容", view.search("讲").single().textContent)
            assertTrue(view.search("笔记").isEmpty())
            assertEquals("https://example.invalid/a", view.search("网址").single().url)
            assertEquals(0, store.database.syncDao().operationCount())
        }
    }

    @Test fun archiveKeepsOriginalRecordsAndRejectsWrites() = runBlocking {
        GuestStore.open(file).use { store ->
            store.database.workspaceDao().insertProject(course)
            val task = TaskEntity("a", "原任务", workspaceId = "c", deadlineDate = "2027-01-03", createdAt = 0, updatedAt = 0)
            val event = FixedEventEntity("e", "原事件", workspaceId = "c", startsAt = 10, endsAt = 20, createdAt = 0)
            store.database.taskDao().insert(task)
            store.database.taskDao().insert(task.copy(id = "b", status = "COMPLETED"))
            store.database.taskDao().insert(task.copy(id = "d", deletedAt = 1))
            store.database.fixedEventDao().insert(event)
            store.saveResource("c", "讲义", "TEXT", "原内容", "")
            val before = store.overview("c").first()!!
            assertEquals(listOf(task), before.unfinished)
            assertEquals(listOf(task), before.deadlines(ZoneId.of("UTC")))
            assertEquals(listOf(event), before.events)
            store.setArchived(course, true)
            assertFailsWith<IllegalStateException> { store.saveResource("c", "新资料", "TEXT", "新内容", "") }
            assertFailsWith<IllegalStateException> { store.saveWorkspace("旧表单", "", null, course) }
            assertEquals(before, store.overview("c").first())
            store.setArchived(store.personalDirectory.first().single(), false)
            assertEquals(before, store.overview("c").first())
            assertEquals("ACTIVE", store.personalDirectory.first().single().status)
        }
    }

    @Test fun unrelatedWorkspaceCannotBeReadOrChanged() = runBlocking {
        GuestStore.open(file).use { store ->
            val other = course.copy(ownerUserId = "other")
            store.database.workspaceDao().insertProject(other)
            assertTrue(store.personalDirectory.first().isEmpty())
            assertNull(store.overview(other.id).first())
            assertFailsWith<IllegalStateException> { store.setArchived(other, true) }
            assertFailsWith<IllegalStateException> { store.saveResource(other.id, "资料", "TEXT", "内容", "") }
            Unit
        }
    }
}
