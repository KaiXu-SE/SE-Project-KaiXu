package com.kaixu.desktop

import com.kaixu.desktop.presentation.viewmodel.scheduling.FixedEventReminders
import com.kaixu.storage.GuestCalendar
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.*

class RestartTest {
    @Test
    fun twoLaunchesShareOnlyTheSelectedGuestDirectory() {
        val root = createTempDirectory("KaiXu 访客 ")
        try {
            val written = launch(root, "write")
            assertTrue(Files.isRegularFile(root.resolve("KaiXu/local/kaixu.db")))
            assertEquals(written, launch(root, "read"))
            launch(root.resolve("other"), "empty")
        } finally {
            assertTrue(root.toFile().deleteRecursively())
        }
    }

    @Test
    fun rescheduleRestartInAnotherZoneThenCancelAndRestart() {
        val root = createTempDirectory("KaiXu 课次 ")
        try {
            val written = launch(root, "move", "Asia/Shanghai")
            assertEquals(written, launch(root, "cancel", "America/Los_Angeles"))
            assertEquals("RESULT cancelled", launch(root, "check", "Asia/Shanghai"))
        } finally {
            assertTrue(root.toFile().deleteRecursively())
        }
    }

    private fun launch(root: Path, action: String, zone: String = "Asia/Shanghai"): String {
        Files.createDirectories(root)
        val output = root.resolve("$action.log")
        val process = ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-Duser.timezone=$zone", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp", System.getProperty("probe.classpath"),
            GuestProbe::class.java.name, action,
        ).apply {
            environment().remove("KAIXU_DATA_ROOT")
            environment()["LOCALAPPDATA"] = root.toString()
            redirectErrorStream(true)
            redirectOutput(output.toFile())
        }.start()
        if (!process.waitFor(40, TimeUnit.SECONDS)) {
            process.destroyForcibly().waitFor()
            fail("访客进程未退出")
        }
        val log = Files.readString(output)
        assertEquals(0, process.exitValue(), log)
        return log.lineSequence().single { it.startsWith("RESULT ") }
    }
}

object GuestProbe {
    @JvmStatic
    fun main(args: Array<String>) = runBlocking {
        AppGraph.open().use { graph ->
            val store = graph.guest
            val action = args.single()
            if (action in setOf("move", "cancel", "check")) {
                val zone = ZoneId.systemDefault()
                val calendar = GuestCalendar(store, zone)
                val original = LocalDate.parse("2026-12-28")
                val start = eventTime("2026-12-28T08:00")
                val moved = eventTime("2027-01-05T10:00")
                val hour = 3600000L
                if (action == "move") {
                    val id = calendar.create("数学", start, start + hour, weekdays = setOf(1),
                        until = original.plusDays(34), reminder = 10)
                    calendar.move(id, original, moved, moved + hour)
                }
                val clock = EventTestClock(moved - 600001)
                val reminders = FixedEventReminders(calendar, clock)
                reminders.poll()
                check(reminders.current == null)
                clock.time++
                reminders.poll()
                check(calendar.occurrences(start, start + hour).isEmpty())
                if (action == "check") {
                    check(reminders.current == null)
                    check(calendar.occurrences(moved, moved + hour).isEmpty())
                    println("RESULT cancelled")
                } else {
                    val date = if (action == "cancel") original.plusDays(7) else original.plusDays(8)
                    val slot = calendar.between(date, date.plusDays(1)).single()
                    check(slot.original == original && slot.row.startsAt == moved)
                    check(reminders.current?.startsAt == moved)
                    println("RESULT " + slot.series + " " + slot.row.id)
                    if (action == "cancel") calendar.cancel(slot.series, slot.original, slot)
                }
                return@use
            }
            val records = store.tasks.first()
            val row = when (args.single()) {
                "write" -> {
                    check(records.isEmpty())
                    store.addTask("离线记录")
                }
                "read" -> records.single()
                else -> {
                    check(records.isEmpty())
                    null
                }
            }
            println("RESULT ${store.path} $row")
        }
    }
}
