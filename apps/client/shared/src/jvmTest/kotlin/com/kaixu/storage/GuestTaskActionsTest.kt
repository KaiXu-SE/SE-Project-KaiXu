package com.kaixu.storage

import com.kaixu.storage.FutureSessionPolicy.CANCEL_FUTURE
import com.kaixu.storage.FutureSessionPolicy.KEEP_FUTURE
import androidx.sqlite.SQLiteException
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.runBlocking
import kotlin.io.path.createTempDirectory
import kotlin.test.*

class GuestTaskActionsTest {
    private val file = createTempDirectory().resolve("test.db")
    private val task = TaskEntity("T", "报告", estimatedMinutes = 90, createdAt = 1, updatedAt = 1)
    private var now = 150L
    private fun actions(store: GuestStore) = GuestTaskActions(store.database) { now }

    private suspend fun seed() {
        GuestStore.open(file).use { store ->
            store.database.taskDao().insert(task)
            for (start in listOf(50L, 100L, 200L, 250L)) store.sessions.add("T", start, start + 50)
        }
        now = 125
    }

    @Test fun previewIsReadOnlyAndKeepingFutureStillTrimsRunningSlot() = runBlocking {
        seed()
        GuestStore.open(file).use { store ->
            val ops = actions(store)
            ops.preview(task)
        }
        GuestStore.open(file).use { store ->
            val ops = actions(store)
            val before = store.sessions.forTask("T")
            assertEquals(task, store.database.taskDao().findById("T"))
            assertEquals(listOf(100L, 150L, 250L, 300L), before.map { it.endsAt })
            ops.complete(ops.preview(task), KEEP_FUTURE)
            val after = store.sessions.forTask("T")
            assertEquals(125L, after[1].endsAt)
            assertEquals(before.first(), after.first())
            assertEquals(before.takeLast(2), after.takeLast(2))
        }
    }

    @Test fun anotherOwnersSlotsStayUntouched() = runBlocking {
        seed()
        BundledSQLiteDriver().open(file.toString()).use {
            it.execSQL("UPDATE work_sessions SET owner_user_id='other' WHERE starts_at >= 200")
        }
        GuestStore.open(file).use { store ->
            val dao = store.database.workSessionDao()
            val before = dao.listByOwnerAndTask("other", "T")
            assertEquals(2, before.size)
            val ops = actions(store)
            val plan = ops.preview(task)
            assertTrue(plan.futureSessions.isEmpty())
            ops.complete(plan, CANCEL_FUTURE)
            assertEquals(before, dao.listByOwnerAndTask("other", "T"))
        }
    }

    @Test fun completeCancelAndRestoreAfterRestart() = runBlocking {
        seed()
        GuestStore.open(file).use { store ->
            val ops = actions(store)
            val preview = ops.preview(task)
            assertEquals(1, preview.running.size)
            assertEquals(2, preview.futureSessions.size)
            assertEquals(task, store.database.taskDao().findById("T"))
            now = 130
            val result = assertIs<CompleteTaskResult.Completed>(ops.complete(preview, CANCEL_FUTURE))
            assertEquals(1, result.shortenedCount)
            assertEquals(2, result.cancelledFutureCount)
            assertEquals(result.task, store.database.taskDao().findById("T"))
            assertEquals(result.task, assertIs<CompleteTaskResult.Completed>(ops.complete(preview, CANCEL_FUTURE)).task)
            assertTrue(store.sessions.inRange(200, 300).isEmpty())
        }
        GuestStore.open(file).use { store ->
            val done = store.database.taskDao().findById("T")!!
            assertEquals(130L, done.completedAt)
            assertEquals("COMPLETED", done.status)
            actions(store).restore(done)
            assertEquals("TODO", store.database.taskDao().findById("T")!!.status)
            assertEquals(listOf(100L, 130L), store.sessions.forTask("T").map { it.endsAt })
            store.sessions.add("T", 200, 250)
            Unit
        }
    }

    @Test fun keepFutureAndRejectStalePlan() = runBlocking {
        seed()
        GuestStore.open(file).use { store ->
            val ops = actions(store)
            val old = ops.preview(task)
            store.sessions.add("T", 300, 350)
            assertTrue(assertIs<CompleteTaskResult.NeedsFutureSessionDecision>(ops.complete(old, CANCEL_FUTURE)).refreshed)
            val fresh = ops.preview(task)
            now = 200
            assertTrue(assertIs<CompleteTaskResult.NeedsFutureSessionDecision>(ops.complete(fresh, KEEP_FUTURE)).refreshed)
            val all = store.sessions.forTask("T")
            ops.complete(ops.preview(task), KEEP_FUTURE)
            assertEquals(all, store.sessions.forTask("T"))
        }
    }

    @Test fun failedCancellationRollsBackTaskAndRunningSlot() = runBlocking {
        seed()
        BundledSQLiteDriver().open(file.toString()).use {
            it.execSQL("""INSERT INTO focus_sessions
                (id,owner_user_id,work_session_id,status,started_at,created_at,updated_at)
                SELECT 'F','guest',id,'ACTIVE',100,100,100 FROM work_sessions WHERE starts_at = 200""")
            it.execSQL("""CREATE TRIGGER fail BEFORE UPDATE ON work_sessions WHEN NEW.starts_at = 250
                BEGIN SELECT RAISE(ABORT,'test failure'); END""")
        }
        GuestStore.open(file).use { store ->
            val ops = actions(store)
            val before = ops.preview(task)
            val rejected = assertFailsWith<SQLiteException> { ops.complete(before, CANCEL_FUTURE) }
            assertContains(rejected.message.orEmpty(), "test failure")
            assertEquals("ACTIVE", store.database.focusSessionDao().findById("F")?.status)
            assertEquals(before, ops.preview(task))
        }
    }

    @Test fun independentEstimateAndDetachedNotesSurviveRestart() = runBlocking {
        seed()
        BundledSQLiteDriver().open(file.toString()).use {
            it.execSQL("UPDATE work_sessions SET note='备注', local_notes='本人', stage_id='stage'")
        }
        GuestStore.open(file).use { store ->
            val ops = actions(store)
            ops.saveEstimate(task, 30, null)
            assertEquals(30, ops.estimate(task)?.minutes)
            assertEquals(task, store.database.taskDao().findById("T"))
            assertFailsWith<IllegalStateException> { ops.saveEstimate(task, 60, null) }
            ops.delete(task)
            assertFailsWith<IllegalStateException> { ops.delete(task) }
        }
        GuestStore.open(file).use { store ->
            assertNull(store.database.taskDao().findById("T"))
            assertNull(store.database.syncDao().estimate("guest", "T"))
            assertFails { store.sessions.add("T", 400, 450) }
            val slots = store.sessions.inRange(0, 400)
            assertEquals(listOf(50L, 100L, 200L, 250L), slots.map { it.startsAt })
            assertTrue(slots.all { it.taskId == null && it.stageId == null && it.note == "备注" && it.localNotes == "本人" })
        }
    }

    @Test fun rejectOutOfRangeEstimate() = runBlocking {
        seed()
        GuestStore.open(file).use { store ->
            val ops = actions(store)
            assertFailsWith<IllegalArgumentException> { ops.saveEstimate(task, 100_001, null) }
            assertNull(ops.estimate(task))
        }
    }

    @Test fun clearEstimatePreservesRevisionAndZeroIsAValue() = runBlocking {
        seed()
        GuestStore.open(file).use { store ->
            val ops = actions(store)
            assertFailsWith<IllegalArgumentException> { ops.saveEstimate(task, null, null) }
            ops.saveEstimate(task, 0, null)
            val zero = assertNotNull(ops.estimate(task))
            assertEquals(0, zero.minutes)
            ops.saveEstimate(task, 100_000, zero)
            val current = assertNotNull(ops.estimate(task))
            val conflict = assertFailsWith<EstimateChanged> { ops.saveEstimate(task, 2, zero) }
            assertEquals(current, conflict.latest)
            ops.saveEstimate(task, null, current)
            val cleared = assertNotNull(ops.estimate(task))
            assertNull(cleared.minutes)
            assertEquals(3L, cleared.revision)
            assertEquals(task, store.database.taskDao().findById("T"))
        }
    }

    @Test fun deleteInterruptsPausedFocusAndClearsTargets() = runBlocking {
        val project = seedSession(file)
        GuestStore.open(file).use { store ->
            store.database.workSessionMilestoneDao().bindGuestTargets("H1", listOf(firstStage), 2)
        }
        BundledSQLiteDriver().open(file.toString()).use {
            it.execSQL("""INSERT INTO focus_sessions
                (id,owner_user_id,work_session_id,status,started_at,created_at,updated_at)
                VALUES ('F','guest','H1','PAUSED',50,50,50)""")
            it.execSQL("""INSERT INTO focus_segments
                (id,session_id,client_segment_id,starts_at,ends_at,mode)
                VALUES ('S','F','C',50,160,'FOCUS')""")
        }
        GuestStore.open(file).use { store ->
            actions(store).delete(project)
            val focus = assertNotNull(store.database.focusSessionDao().findById("F"))
            assertEquals("INTERRUPTED", focus.status)
            assertEquals(160L, focus.endedAt)
            assertEquals(1, store.database.focusSegmentDao().forSession("F").size)
            assertTrue(store.database.workSessionMilestoneDao().forSession("H1").isEmpty())
            assertNull(store.sessions.inRange(100, 200).single().taskId)
            assertTrue(store.database.resourceDao().forTask("T1").isEmpty())
        }
    }

    @Test fun taskRevisionChangeRequiresNewDecisionEvenWhenSlotsMatch() = runBlocking {
        seed()
        GuestStore.open(file).use { store ->
            val ops = actions(store)
            val original = ops.preview(task)
            val changed = task.copy(title = "修订报告", localRevision = 2)
            store.database.taskSessionDao().updateTask(changed)
            val refreshed = assertIs<CompleteTaskResult.NeedsFutureSessionDecision>(ops.complete(original, CANCEL_FUTURE))
            assertTrue(refreshed.refreshed)
            assertEquals(changed, refreshed.task)
            assertEquals(original.futureSessions, refreshed.futureSessions)
            assertEquals(changed, store.database.taskDao().findById(task.id))
        }
    }

    @Test fun retainedFutureCanBeCancelledWhileTaskIsComplete() = runBlocking<Unit> {
        seed()
        now = 200
        GuestStore.open(file).use { store ->
            val ops = actions(store)
            val result = assertIs<CompleteTaskResult.Completed>(ops.complete(ops.preview(task), KEEP_FUTURE))
            assertEquals(2, result.retainedFutureCount)
            assertEquals(0, result.shortenedCount)
            store.sessions.cancel(store.sessions.inRange(200, 250).single())
            assertEquals(1, store.sessions.inRange(200, 300).size)
            assertFailsWith<IllegalArgumentException> { store.sessions.add("T", 400, 450) }
        }
    }
}
