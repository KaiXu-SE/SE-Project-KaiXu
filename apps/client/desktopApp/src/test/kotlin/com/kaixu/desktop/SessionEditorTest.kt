package com.kaixu.desktop

import java.time.ZoneId
import kotlin.test.*

class SessionEditorTest {
    private val zone = ZoneId.of("America/New_York")

    @Test
    fun acceptsCrossMidnightAndRejectsInvalidIntervals() {
        val start = "2027-01-01 23:30"
        val end = "2027-01-02 00:30"
        val draft = parseSession("T", start, end, null, zone)
        assertEquals(3_600_000L, draft.end - draft.start)
        for (invalid in listOf(start, "2027-01-01 22:00", "2027-02-29 12:00", "24:00")) {
            assertFailsWith<IllegalArgumentException> { parseSession("T", start, invalid, null, zone) }
        }
    }

    @Test
    fun rejectsSkippedAndAmbiguousLocalTimes() {
        for (start in listOf("2026-03-08 02:30", "2026-11-01 01:30")) {
            assertFailsWith<IllegalArgumentException> {
                parseSession("T", start, "2026-12-01 12:00", null, zone)
            }
        }
    }
}
