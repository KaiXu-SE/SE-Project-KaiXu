package com.kaixu.storage

import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlin.io.path.createTempDirectory
import kotlin.test.*

class ScheduleTest {
    private fun fixture(block: suspend (GuestStore) -> Unit) = runBlocking {
        GuestStore.open(createTempDirectory().resolve("guest.db")).use { store ->
            store.database.taskDao().insert(TaskEntity("T", "报告", deadlineAt = 500, createdAt = 1, updatedAt = 1))
            block(store)
        }
    }

    @Test
    fun changedConflictsRequireAnotherDecision() = fixture { store ->
        val sessions = store.sessions
        val draft = SessionDraft("T", 400, 600)
        val first = assertIs<ScheduleWarning>(sessions.save(draft))
        assertEquals(500L, first.deadline)
        assertTrue(first.conflicts.isEmpty())
        val other = store.addTask("阅读")
        sessions.add(other.id, 350, 450)
        val event = FixedEventEntity("E", "开会", startsAt = 450, endsAt = 520, createdAt = 1)
        store.database.fixedEventDao().insert(event)
        store.database.fixedEventDao().insert(event.copy(id = "gone", deletedAt = 2))
        val second = assertIs<ScheduleWarning>(sessions.save(draft, first.confirm(false, true)))
        assertEquals(listOf("阅读", "开会"), second.conflicts.map { it.title })
        assertNull(second.confirm(true, false))
        assertNull(second.confirm(false, true))
        val accepted = assertNotNull(second.confirm(true, true))
        assertIs<ScheduleWarning>(sessions.save(draft.copy(end = 601), accepted))
        assertTrue(sessions.forTask("T").isEmpty())
        val saved = assertIs<SavedSession>(sessions.save(draft, accepted)).row
        assertTrue(sessions.forTask("T").single().overlapConfirmed)
        sessions.move(saved, 300, 350)
        assertFalse(sessions.forTask("T").single().overlapConfirmed)
        assertFailsWith<IllegalStateException> { sessions.move(saved, 100, 200) }
    }

    @Test
    fun dateDeadlineUsesNextLocalMidnight() = fixture { store ->
        val zone = ZoneId.of("America/New_York")
        val day = LocalDate.parse("2026-03-08")
        val limit = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        store.database.taskDao().insert(TaskEntity("D", "作业", deadlineDate = day.toString(), createdAt = 1, updatedAt = 1))
        val draft = SessionDraft("D", limit - 1000, limit)
        val row = assertIs<SavedSession>(store.sessions.save(draft, zone = zone)).row
        val warning = assertIs<ScheduleWarning>(store.sessions.save(draft.copy(end = limit + 1, editing = row), zone = zone))
        assertEquals(limit, warning.deadline)
        assertTrue(warning.conflicts.isEmpty())
    }

    @Test
    fun crossWorkspaceCourseAndRetainedDeadlineSurviveReopen() = runBlocking {
        val file = createTempDirectory().resolve("guest.db")
        seedSession(file)
        val day = LocalDate.parse("2027-01-01").atStartOfDay(ZoneId.of("Asia/Shanghai"))
        fun at(hour: Long, minute: Long = 0) = day.plusHours(hour).plusMinutes(minute).toInstant().toEpochMilli()
        val task = TaskEntity("T", "报告", deadlineAt = at(10, 30), createdAt = 1, updatedAt = 1)
        GuestStore.open(file).use { store ->
            store.database.taskDao().insert(task)
            store.database.fixedEventDao().insert(
                FixedEventEntity("E", "课程", workspaceId = "P1", startsAt = at(9), endsAt = at(10), createdAt = 1)
            )
            val first = store.sessions.add("T", at(10), at(10, 30))
            val earlier = store.sessions.add("T", at(-14), at(-13))
            val draft = SessionDraft("T", at(9, 30), at(11), first)
            val warning = assertIs<ScheduleWarning>(store.sessions.save(draft))
            assertEquals("课程", warning.conflicts.single().title)
            assertEquals(task.deadlineAt, warning.deadline)
            assertIs<SavedSession>(store.sessions.save(draft, warning.confirm(true, true)))
            assertEquals(earlier, store.sessions.forTask("T").first())
            store.sessions.cancel(earlier)
        }
        GuestStore.open(file).use { store ->
            assertEquals(task, store.database.taskDao().findById("T"))
            val row = store.sessions.forTask("T").single()
            assertEquals(at(9, 30), row.startsAt)
            assertTrue(row.overlapConfirmed)
            assertTrue(store.sessions.inRange(at(-14), at(-13)).isEmpty())
        }
    }

    @Test
    fun competingWritesCannotBothPassWithoutConfirmation() = fixture { store ->
        kotlinx.coroutines.coroutineScope {
            val results = List(2) { async { store.sessions.save(SessionDraft("T", 100, 500)) } }.awaitAll()
            assertEquals(1, results.filterIsInstance<SavedSession>().size)
            assertEquals(1, results.filterIsInstance<ScheduleWarning>().size)
        }
    }

    @Test fun deadlinePrecisionChangeInvalidatesConfirmation() = fixture { store ->
        val task = TaskEntity("D", "阅读", deadlineDate = "1970-01-01", createdAt = 1, updatedAt = 1)
        store.database.taskDao().insert(task)
        val zone = ZoneId.of("UTC")
        val draft = SessionDraft("D", 86_400_000, 86_460_000)
        val warning = assertIs<ScheduleWarning>(store.sessions.save(draft, zone = zone))
        store.database.taskSessionDao().updateTask(task.copy(deadlineDate = null, deadlineAt = warning.deadline))
        assertIs<ScheduleWarning>(store.sessions.save(draft, warning.confirm(false, true), zone))
        assertTrue(store.sessions.forTask("D").isEmpty())
    }

    @Test fun guestCannotScheduleAnotherOwnersPersonalTask() = fixture { store ->
        store.database.taskDao().insert(TaskEntity("private", "报告", createdBy = "other", createdAt = 1, updatedAt = 1))
        assertFailsWith<IllegalArgumentException> { store.sessions.add("private", 100, 200) }
    }
}
