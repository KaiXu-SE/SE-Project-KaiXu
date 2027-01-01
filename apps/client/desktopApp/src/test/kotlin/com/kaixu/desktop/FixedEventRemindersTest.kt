package com.kaixu.desktop

import com.kaixu.desktop.presentation.viewmodel.scheduling.FixedEventReminders
import com.kaixu.storage.GuestCalendar
import com.kaixu.storage.GuestStore
import java.time.*
import kotlin.io.path.createTempDirectory
import kotlin.test.*
import kotlinx.coroutines.runBlocking

internal class EventTestClock(var time: Long) : Clock() {
    override fun getZone(): ZoneId = ZoneId.of("Asia/Shanghai")
    override fun withZone(zone: ZoneId): Clock = fixed(instant(), zone)
    override fun instant(): Instant = Instant.ofEpochMilli(time)
}

internal fun eventTime(value: String) =
    LocalDateTime.parse(value).atZone(ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli()

class FixedEventRemindersTest {
    @Test fun movedOvernightClassNotifiesOnceAndCancelHidesPendingReminder() = runBlocking {
        val dir = createTempDirectory()
        try {
            GuestStore.open(dir.resolve("test.db")).use { store ->
                val cal = GuestCalendar(store, ZoneId.of("Asia/Shanghai"))
                val start = eventTime("2026-12-28T08:00")
                val moved = eventTime("2027-01-05T00:10")
                val day = LocalDate.parse("2026-12-28")
                val id = cal.create("高数", start, start + 3600000, weekdays = setOf(1),
                    until = day.plusDays(14), reminder = 30)
                cal.move(id, day, moved, moved + 3600000)
                val clock = EventTestClock(moved - 1800001)
                val reminders = FixedEventReminders(cal, clock)
                assertEquals(1L, reminders.poll())
                assertNull(reminders.current)
                clock.time++
                reminders.poll()
                assertEquals(moved, reminders.current?.startsAt)
                cal.cancel(id, day)
                reminders.poll()
                assertNull(reminders.current)
                val next = start + 14 * 86400000L
                clock.time = next - 1800000
                reminders.poll()
                reminders.dismiss(assertNotNull(reminders.current))
                clock.time--
                reminders.poll()
                clock.time++
                reminders.poll()
                assertNull(reminders.current)
            }
        } finally {
            dir.toFile().deleteRecursively()
        }
    }
}
