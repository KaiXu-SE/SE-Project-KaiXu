package com.kaixu.storage

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import java.time.LocalDate
import java.time.ZoneId
import com.kaixu.domain.usecase.scheduling.FixedEventSchedule.FutureExceptionExists
import kotlin.io.path.createTempDirectory
import kotlin.test.*
import kotlinx.coroutines.runBlocking

class GuestCalendarTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val monday = LocalDate.parse("2026-12-28")
    private fun at(days: Long, hour: Int) =
        monday.plusDays(days).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun scenario(block: suspend (GuestStore, GuestCalendar) -> Unit) = runBlocking {
        val temp = createTempDirectory("calendar-")
        try {
            GuestStore.open(temp.resolve("test.db")).use { block(it, GuestCalendar(it, zone)) }
        } finally {
            temp.toFile().deleteRecursively()
        }
    }

    @Test fun crossWeekAndCancel() = scenario { store, calendar ->
        val id = calendar.create("高数", at(0, 8), at(0, 9), weekdays = setOf(1),
            until = monday.plusDays(7), reminder = 10)
        calendar.move(id, monday, at(8, 10), at(8, 11))
        val moved = calendar.between(monday.plusDays(8), monday.plusDays(9)).single()
        assertEquals(at(8, 10) - 600000L, moved.reminderAt)
        calendar.move(id, monday, at(8, 12), at(8, 13))
        val slots = calendar.between(monday, monday.plusDays(16))
        assertEquals(listOf(at(7, 8), at(8, 12)), slots.map { it.row.startsAt })
        assertEquals(moved.row.id, slots.last().row.id)
        assertFalse(slots.last().overlaps(at(8, 11), at(8, 12)))
        assertTrue(slots.last().overlaps(at(8, 12), at(8, 14)))
        calendar.cancel(id, monday)
        calendar.cancel(id, monday)
        val left = calendar.between(monday, monday.plusDays(16))
        assertEquals(at(7, 8) - 600000L, left.single().reminderAt)
        assertFalse(left.any { it.overlaps(at(8, 12), at(8, 13)) })
        assertEquals(2, store.database.fixedEventDao().guestRows().size)
    }

    @Test fun invalidWritesDoNotChangeSchedule() = scenario { _, c ->
        assertFailsWith<IllegalArgumentException> { c.create("课", at(0, 8), at(0, 8)) }
        assertFailsWith<IllegalArgumentException> { c.create("课", at(0, 8), at(0, 9), "missing") }
        val id = c.create("课", at(0, 8), at(0, 9), weekdays = setOf(1), until = monday.plusDays(21))
        assertFailsWith<IllegalArgumentException> { c.move(id, monday, at(0, 9), at(0, 8)) }
        assertFailsWith<IllegalArgumentException> { c.cancel(id, monday.plusDays(1)) }
        assertEquals(at(0, 8), c.between(monday, monday.plusDays(1)).single().row.startsAt)
    }

    @Test fun splitRetainsHistoryAndMovedInException() = scenario { _, c ->
        val id = c.create("数学", at(0, 8), at(0, 9), weekdays = setOf(1),
            until = monday.plusDays(14), reminder = 10)
        c.move(id, monday, at(8, 12), at(8, 13))
        val cut = c.between(monday.plusDays(7), monday.plusDays(8)).single()
        c.rescheduleFrom(cut, at(7, 9), at(7, 10))
        val all = c.between(monday, monday.plusDays(29))
        assertEquals(listOf(at(7, 9), at(8, 12), at(14, 9)), all.map { it.row.startsAt })
        assertEquals(at(14, 9) - 600000L, all.last().reminderAt)
        assertEquals(monday, all[1].original)
    }

    @Test fun splitRefusesToLoseCancellations() = scenario { _, c ->
        val id = c.create("数学", at(0, 8), at(0, 9), weekdays = setOf(1), until = monday.plusDays(21))
        c.cancel(id, monday.plusDays(14))
        val cut = c.between(monday.plusDays(7), monday.plusDays(8)).single()
        assertFailsWith<FutureExceptionExists> { c.rescheduleFrom(cut, at(7, 9), at(7, 10)) }
        assertEquals(listOf(at(0, 8), at(7, 8)), c.between(monday, monday.plusDays(21)).map { it.row.startsAt })
    }

    @Test fun remindersFollowActualDayAndSkipCancellation() = scenario { _, c ->
        val id = c.create("夜课", at(0, 8), at(0, 9), weekdays = setOf(1), until = monday.plusDays(21), reminder = 30)
        c.move(id, monday, at(8, 0), at(8, 1))
        val due = at(8, 0) - 1800000L
        assertEquals(due, c.between(monday.plusDays(8), monday.plusDays(9)).single().reminderAt)
        assertTrue(c.occurrences(at(0, 7), at(0, 9)).isEmpty())
        c.cancel(id, monday)
        assertTrue(c.occurrences(due, at(8, 1)).isEmpty())
    }

    @Test fun confirmationBoundToCurrentConflicts() = scenario { _, c ->
        c.create("考试", at(0, 8), at(0, 9))
        val first = assertFailsWith<ConfirmationRequired> { c.create("实验", at(0, 8), at(0, 11)) }
        c.create("早课", at(0, 9), at(0, 10))
        val second = assertFailsWith<ConfirmationRequired> {
            c.create("实验", at(0, 8), at(0, 11), confirmed = first.snapshot)
        }
        assertEquals(2, second.snapshot.conflicts.size)
        c.create("实验", at(0, 8), at(0, 11), confirmed = second.snapshot)
        assertEquals(3, c.between(monday, monday.plusDays(1)).size)
    }

    @Test fun moveOntoSameSeriesNeedsConfirmation() = scenario { _, c ->
        val id = c.create("课", at(0, 8), at(0, 9), location = "东楼",
            weekdays = setOf(1), until = monday.plusDays(14))
        val conflict = assertFailsWith<ConfirmationRequired> { c.move(id, monday, at(7, 8), at(7, 9)) }
        c.move(id, monday, at(7, 8), at(7, 9), conflict.snapshot)
        val result = c.between(monday, monday.plusDays(8))
        assertEquals(2, result.size)
        assertTrue(result.all { it.location == "东楼" })
    }

    @Test fun singleEventsKeepIdentity() = scenario { _, c ->
        val id = c.create("考试", at(0, 8), at(0, 9))
        c.move(id, monday, at(1, 9), at(1, 10))
        assertEquals(id, c.between(monday, monday.plusDays(7)).single().row.id)
        c.cancel(id, monday.plusDays(1))
        assertTrue(c.between(monday, monday.plusDays(7)).isEmpty())
    }

    @Test fun dayAndWeekOnlyShowOwnActiveSessions() = scenario { store, c ->
        val db = store.database
        db.workspaceDao().insert(WorkspaceEntity("math", "guest", "COURSE", "数学", createdAt = 1L))
        db.taskDao().insert(TaskEntity(id = "t", title = "作业", workspaceId = "math", createdAt = 1L, updatedAt = 1L))
        store.sessions.add("t", at(0, 23), at(1, 1))
        val own = store.sessions.forTask("t").single()
        BundledSQLiteDriver().open(store.path.toString()).use { sql ->
            sql.execSQL("""INSERT INTO work_sessions
                (id,owner_user_id,task_id,starts_at,ends_at,status,is_locked,overlap_confirmed,
                 created_at,updated_at,updated_by,local_revision,sync_state)
                VALUES ('other','other','t',${own.startsAt},${own.endsAt},'PLANNED',0,0,1,1,'other',1,'LOCAL_ONLY'),
                       ('cancelled','guest','t',${own.startsAt},${own.endsAt},'CANCELLED',0,0,1,1,'guest',1,'LOCAL_ONLY'),
                       ('detached','guest',NULL,${own.startsAt},${own.endsAt},'PLANNED',0,0,1,1,'guest',1,'LOCAL_ONLY')""")
        }
        assertEquals(own.id, c.sessions(monday, monday.plusDays(7), "math").single().id)
        assertEquals(setOf(own.id, "detached"), c.sessions(monday.plusDays(1), monday.plusDays(2)).map { it.id }.toSet())
        assertTrue(c.sessions(monday.plusDays(2), monday.plusDays(3)).isEmpty())
    }

    @Test fun legacyRowsRemainVisibleAndKeepLocationWhenMoved() = scenario { store, c ->
        store.database.fixedEventDao().insert(FixedEventEntity(
            id = "legacy", title = "课", startsAt = at(0, 8), endsAt = at(0, 9),
            repeatWeekdays = "1", localNotes = """{"location":"东楼"}""", createdAt = 1L))
        val date = monday.plusDays(7)
        assertTrue(c.between(date, date.plusDays(1)).isEmpty())
        assertEquals("legacy", c.unresolvedSeries().single().id)
        c.confirmTimezone("legacy", zone.id)
        assertEquals("东楼", c.between(date, date.plusDays(1)).single().location)
        c.move("legacy", date, at(8, 9), at(8, 10))
        assertEquals("东楼", c.between(date, date.plusDays(2)).single().location)
        assertEquals(2, store.database.fixedEventDao().guestRows().size)
    }

    @Test fun workspaceAfterReopen() = runBlocking {
        val temp = createTempDirectory("reopen-")
        val path = temp.resolve("test.db")
        try {
            GuestStore.open(path).use {
                it.database.workspaceDao().insert(WorkspaceEntity("math", "guest", "COURSE", "高数", createdAt = 1L))
                val c = GuestCalendar(it, zone)
                c.create("晚课", at(0, 23), at(1, 1), "math", "东楼")
                c.create("其他", at(1, 9), at(1, 10))
            }
            GuestStore.open(path).use {
                val slot = GuestCalendar(it, zone).between(monday.plusDays(1), monday.plusDays(2), "math").single()
                assertEquals("东楼", slot.location)
                assertEquals("math", slot.row.workspaceId)
            }
        } finally {
            temp.toFile().deleteRecursively()
        }
    }

    private suspend fun math(c: GuestCalendar) =
        c.create("数学", at(0, 8), at(0, 9), weekdays = setOf(1), until = monday.plusDays(34), reminder = 10)

    @Test fun reverseMoveAndCancellationBlockSplitInOriginalDateOrder() = scenario { store, c ->
        val id = math(c)
        c.cancel(id, monday.plusDays(21))
        c.move(id, monday.plusDays(14), at(6, 10), at(6, 11))
        val rows = store.database.fixedEventDao().guestRows()
        val result = assertFailsWith<FutureExceptionExists> {
            c.rescheduleFrom(id, monday.plusDays(7), at(7, 9), at(7, 10))
        }
        assertEquals(listOf("2027-01-11", "2027-01-18"), result.affected.map { it.originalDate })
        assertEquals(at(6, 10), result.affected.first().startsAt)
        assertTrue(result.affected.last().isCancelled)
        assertEquals(rows, store.database.fixedEventDao().guestRows())
        val early = c.between(monday.plusDays(6), monday.plusDays(7)).single()
        assertEquals(at(6, 10) - 600000, early.reminderAt)
        assertEquals(at(7, 8), c.between(monday.plusDays(7), monday.plusDays(8)).single().row.startsAt)
        assertTrue(c.between(monday.plusDays(14), monday.plusDays(15)).isEmpty())
    }

    @Test fun cutIncludesMovedOrCancelledOccurrence() {
        for (cancel in listOf(false, true)) scenario { store, c ->
            val id = math(c)
            val cut = monday.plusDays(7)
            if (cancel) c.cancel(id, cut) else c.move(id, cut, at(8, 10), at(8, 11))
            val rows = store.database.fixedEventDao().guestRows()
            val result = assertFailsWith<FutureExceptionExists> {
                c.rescheduleFrom(id, cut, at(7, 9), at(7, 10))
            }
            assertEquals("2027-01-04", result.affected.single().originalDate)
            assertEquals(cancel, result.affected.single().isCancelled)
            assertEquals(rows, store.database.fixedEventDao().guestRows())
            val day = c.between(cut, cut.plusDays(2))
            if (cancel) assertTrue(day.isEmpty()) else assertEquals(at(8, 10) - 600000, day.single().reminderAt)
            assertEquals(at(14, 8), c.between(cut.plusDays(7), cut.plusDays(8)).single().row.startsAt)
        }
    }

    @Test fun staleEditorCannotOverwriteNewOrChangedExceptions() = scenario { _, c ->
        val id = math(c)
        val initial = c.between(monday, monday.plusDays(1)).single()
        c.move(id, monday, at(8, 10), at(8, 11), snapshot = initial)
        val moved = c.between(monday.plusDays(8), monday.plusDays(9)).single()
        assertFailsWith<IllegalArgumentException> { c.cancel(id, monday, initial) }
        c.move(id, monday, at(9, 14), at(9, 15), snapshot = moved)
        assertFailsWith<IllegalArgumentException> { c.move(id, monday, at(9, 9), at(9, 10), snapshot = moved) }
        assertEquals(at(9, 14), c.between(monday.plusDays(9), monday.plusDays(10)).single().row.startsAt)
    }

    @Test fun restartInAnotherZoneAndWriteFailuresKeepIdentityAndReminder() = runBlocking {
        val temp = createTempDirectory("exceptions-")
        val path = temp.resolve("guest.db")
        try {
            val id = GuestStore.open(path).use { store ->
                val c = GuestCalendar(store, zone)
                val series = math(c)
                c.move(series, monday, at(8, 10), at(8, 11))
                series
            }
            GuestStore.open(path).use { store ->
                val west = ZoneId.of("America/Los_Angeles")
                val c = GuestCalendar(store, west)
                val date = monday.plusDays(7)
                val moved = c.between(date, date.plusDays(1)).single()
                assertEquals(monday, moved.original)
                assertEquals(18, java.time.Instant.ofEpochMilli(moved.row.startsAt).atZone(west).hour)
                assertEquals(at(8, 10) - 600000, moved.reminderAt)
                val ordinary = c.between(date.minusDays(1), date).single()
                assertEquals(date, ordinary.original)
                assertEquals(at(7, 8), ordinary.row.startsAt)
                val rows = store.database.fixedEventDao().guestRows()
                BundledSQLiteDriver().open(path.toString()).use { sql ->
                    sql.execSQL("""CREATE TRIGGER fail_move AFTER UPDATE ON fixed_events
                        WHEN NEW.is_override=1 BEGIN SELECT RAISE(ABORT,'move interrupted'); END""")
                    sql.execSQL("""CREATE TRIGGER fail_split BEFORE INSERT ON fixed_events
                        WHEN NEW.is_override=0 BEGIN SELECT RAISE(ABORT,'split interrupted'); END""")
                }
                val move = assertFails { c.move(id, monday, at(9, 14), at(9, 15)) }
                assertContains(move.toString(), "move interrupted")
                val split = assertFails { c.rescheduleFrom(ordinary, at(7, 9), at(7, 10)) }
                assertContains(split.toString(), "split interrupted")
                assertEquals(rows, store.database.fixedEventDao().guestRows())
                assertEquals(0L, c.revision.value)
                BundledSQLiteDriver().open(path.toString()).use { sql ->
                    sql.execSQL("DROP TRIGGER fail_move")
                    sql.execSQL("DROP TRIGGER fail_split")
                }
            }
            GuestStore.open(path).use { store ->
                val c = GuestCalendar(store, zone)
                val slots = c.between(monday, monday.plusDays(10))
                assertEquals(listOf(at(7, 8), at(8, 10)), slots.map { it.row.startsAt })
                assertEquals(at(8, 10) - 600000, slots.last().reminderAt)
                c.cancel(id, monday)
            }
            GuestStore.open(path).use { store ->
                val c = GuestCalendar(store, zone)
                c.cancel(id, monday)
                assertEquals(at(7, 8), c.between(monday, monday.plusDays(10)).single().row.startsAt)
                assertEquals(2, store.database.fixedEventDao().guestRows().size)
            }
        } finally {
            temp.toFile().deleteRecursively()
        }
    }

    @Test fun sessionsCheckMovedOccurrenceAndReleaseBothOldAndCancelledSlots() = scenario { store, c ->
        val series = math(c)
        val task = store.addTask("复习")
        val sessions = store.sessions
        c.move(series, monday, at(8, 10), at(8, 11))
        // 场景 F。旧日程已释放，首尾相接可以直接保存。
        sessions.add(task.id, at(0, 8), at(0, 9))
        val adjacent = sessions.add(task.id, at(8, 11), at(8, 12))
        val overlap = SessionDraft(task.id, at(8, 10) + 1800000, at(8, 11) + 1800000, adjacent)
        val warning = assertIs<ScheduleWarning>(sessions.save(overlap))
        assertEquals("数学", warning.conflicts.single().title)
        assertEquals(at(8, 10), warning.conflicts.single().start)
        val confirmed = assertNotNull(warning.confirm(overlaps = true, overdue = false))
        c.move(series, monday, at(8, 10), at(8, 11) - 60000)
        assertIs<ScheduleWarning>(sessions.save(overlap, confirmed))
        c.cancel(series, monday)
        assertIs<SavedSession>(sessions.save(overlap))
        assertIs<ScheduleWarning>(sessions.save(SessionDraft(task.id, at(7, 8), at(7, 9))))
        assertEquals(2, sessions.forTask(task.id).size)
    }

    @Test fun eventAndSessionCheckEachOther() = scenario { store, c ->
        val task = store.addTask("实验")
        store.sessions.add(task.id, at(7, 8), at(7, 9))
        val conflict = assertFailsWith<ConfirmationRequired> { math(c) }
        assertEquals(at(7, 8), conflict.snapshot.conflicts.single().startsAt)
        c.create("数学", at(0, 8), at(0, 9), weekdays = setOf(1), until = monday.plusDays(34),
            reminder = 10, confirmed = conflict.snapshot)
        assertEquals(1, c.between(monday.plusDays(7), monday.plusDays(8)).size)
    }
}
