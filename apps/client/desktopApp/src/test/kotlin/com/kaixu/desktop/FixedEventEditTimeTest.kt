package com.kaixu.desktop

import com.kaixu.desktop.presentation.ui.scheduling.formatEventEditTime
import com.kaixu.desktop.presentation.ui.scheduling.parseEventEditTime
import java.time.Instant
import kotlin.test.*

class FixedEventEditTimeTest {
    private val zone = java.time.ZoneId.of("Asia/Shanghai")
    @Test
    fun unchangedDisplayPreservesSecondsAndMilliseconds() {
        val original = Instant.parse("2026-11-08T03:20:47.123Z").toEpochMilli()
        assertEquals("2026-11-08 11:20", formatEventEditTime(original, zone))
        assertEquals(original, parseEventEditTime("2026-11-08 11:20", original, zone))
        assertEquals(Instant.parse("2026-11-08T03:21:00Z").toEpochMilli(), parseEventEditTime("2026-11-08 11:21", original, zone))
    }

    @Test
    fun acceptsFlexibleClockAndKeepsPrecision() {
        val original = Instant.parse("2026-12-31T01:00:47.123Z").toEpochMilli()
        for (input in listOf("9", "009", "09", "9:00", "009:00", " 09 ： 0 ")) {
            val text = "2026-12-31 $input"
            assertEquals(original, parseEventEditTime(text, original, zone))
            assertEquals("2026-12-31 09:00", formatEventEditTime(parseEventEditTime(text, null, zone), zone))
        }
        assertEquals("2026-12-31 09:05", formatEventEditTime(parseEventEditTime("2026-12-31 9:5", null, zone), zone))
    }

    @Test
    fun rejectsInvalidClocksWithoutGuessing() {
        for (input in listOf("", "9:", ":30", "25", "024:00", "9:60", "-1", "930", "9:3:0", "九点")) {
            assertFailsWith<IllegalArgumentException> { parseEventEditTime("2026-12-31 $input", null, zone) }
        }
    }

    @Test
    fun invalidDatesAndTimesAreRejected() {
        val original = Instant.parse("2026-11-08T03:20:47.123Z").toEpochMilli()
        for (input in listOf("2026-02-29 10:00", "2026-11-08 24:00", "2026-13-01 10:00", "2026-11-08 10:60", "2026-1-08 10:00", "0000-11-08 10:00")) {
            try {
                parseEventEditTime(input, original, zone)
                fail("无效时间应被拒绝：$input")
            } catch (_: IllegalArgumentException) {
                // 只允许严格有效的上海当地日期与时刻。
            }
        }
    }
}
