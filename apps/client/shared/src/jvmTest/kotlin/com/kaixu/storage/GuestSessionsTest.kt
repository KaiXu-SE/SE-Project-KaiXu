package com.kaixu.storage

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlin.io.path.createTempDirectory
import kotlin.test.*

class GuestSessionsTest {
    @Test
    fun archivedWorkspaceAllowsManagingExistingPersonalSlotsOnly() = runBlocking {
        val file = createTempDirectory().resolve("guest.db")
        seedSession(file)
        BundledSQLiteDriver().open(file.toString()).use {
            it.execSQL("UPDATE workspaces SET status='ARCHIVED', archived_at=5 WHERE id='P1'")
        }
        GuestStore.open(file).use { store ->
            val sessions = store.sessions
            assertFailsWith<IllegalArgumentException> { sessions.add("T1", 300, 400) }
            sessions.move(sessions.forTask("T1").single(), 200, 300)
            val moved = sessions.inRange(200, 300).single()
            assertEquals(200L, moved.startsAt)
            sessions.cancel(moved)
            assertTrue(sessions.forTask("T1").isEmpty())
            assertEquals("ARCHIVED", store.database.workspaceDao().findById("P1")?.status)
        }
    }

    @Test
    fun multipleSlotsSurviveReopenAndKeepTaskDeadline() = runBlocking {
        val file = createTempDirectory().resolve("guest.db")
        val task = TaskEntity("T", "报告", deadlineAt = 900, createdAt = 1, updatedAt = 1)
        GuestStore.open(file).use { store ->
            store.database.taskDao().insert(task)
            store.sessions.add("T", 300, 400)
            store.sessions.add("T", 100, 200)
        }
        GuestStore.open(file).use { store ->
            val slots = store.sessions.forTask("T")
            assertEquals(listOf(100L, 300L), slots.map { it.startsAt })
            assertEquals(emptyList(), store.sessions.inRange(200, 300))
            assertEquals(slots, store.sessions.inRange(199, 301))
            store.sessions.move(slots.first(), 150, 220)
            assertFailsWith<IllegalStateException> { store.sessions.cancel(slots.first()) }
            store.sessions.cancel(slots.last())
            val remaining = store.sessions.forTask("T").single()
            assertEquals(slots.first().id, remaining.id)
            assertEquals(150L, remaining.startsAt)
            assertEquals(listOf(remaining), store.sessions.inRange(0, 500))
            assertEquals(task, store.database.taskDao().findById("T"))
        }
    }

    @Test
    fun rejectsBadRangesAndUnavailableTasks() = runBlocking {
        GuestStore.open(createTempDirectory().resolve("guest.db")).use { store ->
            val task = store.addTask("报告")
            val dao = store.database.taskDao()
            dao.insert(task.copy(id = "done", status = "COMPLETED", completedAt = 1))
            dao.insert(task.copy(id = "deleted", deletedAt = 1))
            for (id in listOf("missing", "done", "deleted")) {
                assertFailsWith<IllegalArgumentException> { store.sessions.add(id, 1, 2) }
            }
            assertFailsWith<IllegalArgumentException> { store.sessions.add(task.id, 2, 2) }
            assertFailsWith<IllegalArgumentException> { store.sessions.inRange(3, 2) }
            assertTrue(store.sessions.inRange(0, 10).isEmpty())
        }
    }
}
