package com.kaixu.desktop.presentation.ui.scheduling

import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

private val EventTimeFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT)
private val clockInput = Regex("""([0-9]+)(?:\s*[:：]\s*([0-9]+))?""")

/** 整点可省略分钟。只修正格式，越界或不完整的输入留给用户修改。 */
internal fun normalizeEventClock(text: String): String? {
    val match = clockInput.matchEntire(text.trim()) ?: return null
    val hour = match.groupValues[1].toIntOrNull() ?: return null
    val minute = match.groupValues[2].ifEmpty { "0" }.toIntOrNull() ?: return null
    if (hour !in 0..23 || minute !in 0..59) return null
    return LocalTime.of(hour, minute).toString()
}

internal fun formatEventEditTime(millis: Long, zone: ZoneId): String =
    EventTimeFormat.format(Instant.ofEpochMilli(millis).atZone(zone))

/** 未改动显示值时沿用原毫秒值，避免只编辑标题却截断事件的秒或毫秒。 */
internal fun parseEventEditTime(text: String, originalMillis: Long?, zone: ZoneId): Long {
    val input = text.trim()
    val date = input.substringBefore(' ')
    val clock = requireNotNull(normalizeEventClock(input.substringAfter(' ', ""))) {
        "请输入有效时间，例如 9 或 9:05。小时范围为 0–23，分钟范围为 0–59。"
    }
    val value = "$date $clock"
    if (originalMillis != null && value == formatEventEditTime(originalMillis, zone)) return originalMillis
    require(Regex("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}").matches(value)) {
        "请按 yyyy-MM-dd HH:mm 输入日期和时间。"
    }
    try {
        val dateTime = LocalDateTime.parse(value, EventTimeFormat)
        require(dateTime.year in 1..9999) { "请输入有效年份。" }
        val offsets = zone.rules.getValidOffsets(dateTime)
        require(offsets.size == 1) { "该时间在当前时区不存在或不唯一，请重新选择。" }
        return dateTime.toInstant(offsets.single()).toEpochMilli()
    } catch (_: DateTimeException) {
        throw IllegalArgumentException("日期或时间无效，请检查月份、日期及小时分钟。")
    }
}
