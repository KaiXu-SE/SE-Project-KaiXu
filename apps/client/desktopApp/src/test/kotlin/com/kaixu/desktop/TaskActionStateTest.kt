package com.kaixu.desktop

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.kaixu.storage.GuestStore
import com.kaixu.storage.TaskEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.io.path.createTempDirectory
import kotlin.test.*

class TaskActionStateTest {
    private fun scenario(block: suspend (GuestStore, TaskEntity, (String) -> Unit) -> Unit) = runBlocking {
        val dir = createTempDirectory("task-retry")
        val file = dir.resolve("guest.db")
        try {
            GuestStore.open(file).use { store ->
                val task = store.addTask("报告")
                val start = System.currentTimeMillis() + 3600000
                store.sessions.add(task.id, start, start + 3600000)
                block(store, task) { sql ->
                    BundledSQLiteDriver().open(file.toString()).use { it.execSQL(sql) }
                }
            }
        } finally {
            dir.toFile().deleteRecursively()
        }
    }

    private val fail = """CREATE TRIGGER fail BEFORE UPDATE ON work_sessions
        BEGIN SELECT RAISE(ABORT,'temporary failure'); END"""

    @Test fun retryKeepsCancellationAndCommitsOnce() = scenario { store, task, sql ->
        val state = TaskActionState(task, store.taskActions, Action.COMPLETE)
        state.load()
        val before = state.preview
        state.cancel = true
        sql(fail)
        assertFalse(state.submit())
        assertTrue(state.ready && state.cancel && !state.busy)
        assertNotNull(state.error)
        assertEquals(before, store.taskActions.preview(task))
        sql("DROP TRIGGER fail")
        assertTrue(state.submit())
        assertFalse(state.submit())
        assertTrue(store.sessions.forTask(task.id).isEmpty())
        val saved = store.tasks.first().single()
        assertEquals("COMPLETED", saved.status)
        assertEquals(task.localRevision + 1, saved.localRevision)
    }

    @Test fun changedScheduleNeedsAnotherConfirmation() = scenario { store, task, sql ->
        val state = TaskActionState(task, store.taskActions, Action.COMPLETE)
        state.load()
        state.cancel = true
        sql(fail)
        assertFalse(state.submit())
        sql("DROP TRIGGER fail")
        val start = System.currentTimeMillis() + 10800000
        store.sessions.add(task.id, start, start + 3600000)
        assertFalse(state.submit())
        assertTrue(state.ready && !state.cancel)
        assertTrue(state.preview!!.refreshed)
        assertEquals(2, state.preview!!.futureSessions.size)
        assertEquals(task, store.tasks.first().single())
    }

    @Test fun estimateRetainsInputOnWriteFailure() = scenario { store, task, sql ->
        val state = TaskActionState(task, store.taskActions, Action.ESTIMATE)
        state.load()
        state.minutes = "35"
        sql(fail.replace("UPDATE ON work_sessions", "INSERT ON personal_estimates"))
        assertFalse(state.submit())
        assertEquals("35", state.minutes)
        assertTrue(state.ready)
        sql("DROP TRIGGER fail")
        assertTrue(state.submit())
        assertEquals(35, store.taskActions.estimate(task)?.minutes)
    }

    @Test fun lostAccessBlocksRetryAndClearsPreview() = scenario { store, task, sql ->
        val state = TaskActionState(task, store.taskActions, Action.COMPLETE)
        state.load()
        state.cancel = true
        sql("UPDATE tasks SET created_by = 'other'")
        assertFalse(state.submit())
        assertFalse(state.ready)
        assertNull(state.preview)
        assertFalse(state.submit())
        assertEquals("TODO", store.tasks.first().single().status)
    }
}
