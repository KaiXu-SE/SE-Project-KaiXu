package com.kaixu.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kaixu.storage.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import com.kaixu.domain.usecase.scheduling.FixedEventConfirmation
import com.kaixu.domain.usecase.scheduling.FixedEventSchedule
import com.kaixu.desktop.presentation.ui.scheduling.parseEventEditTime
import com.kaixu.desktop.presentation.ui.scheduling.normalizeEventClock
import androidx.compose.ui.focus.onFocusChanged
import java.time.*

@Composable
internal fun CalendarPanel(calendar: GuestCalendar, jump: Long?, consumed: () -> Unit) {
    val zone = calendar.zone
    val scope = rememberCoroutineScope()
    var date by remember { mutableStateOf(LocalDate.now(zone)) }
    var unresolved by remember { mutableStateOf(listOf<FixedEventEntity>()) }
    var resolving by remember { mutableStateOf<FixedEventEntity?>(null) }
    var zoneInput by remember { mutableStateOf("") }
    var spaces by remember { mutableStateOf(listOf<WorkspaceEntity>()) }
    var space by remember { mutableStateOf<WorkspaceEntity?>(null) }
    var slots by remember { mutableStateOf(listOf<EventSlot>()) }
    var sessions by remember { mutableStateOf(listOf<WorkSessionEntity>()) }
    var editing by remember { mutableStateOf<EventSlot?>(null) }
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var start by remember { mutableStateOf("08:00") }
    var end by remember { mutableStateOf("09:00") }
    var pending by remember { mutableStateOf<FixedEventConfirmation?>(null) }
    var untilText by remember { mutableStateOf("") }
    var overnight by remember { mutableStateOf(false) }
    var extraDays by remember { mutableStateOf(emptySet<Int>()) }
    var weekly by remember { mutableStateOf(false) }
    var weekView by remember { mutableStateOf(false) }
    var future by remember { mutableStateOf(false) }
    var cancelling by remember { mutableStateOf<EventSlot?>(null) }
    val first = if (weekView) date.with(DayOfWeek.MONDAY) else date
    var reminder by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var revision by remember { mutableStateOf(0) }
    fun clock(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
    fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    fun range(a: Long, b: Long): String {
        val nextDay = if (day(a) == day(b)) "" else day(b).toString() + " "
        return "${day(a)}  ${clock(a)}–$nextDay${clock(b)}"
    }
    fun submit(action: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                action()
                revision++
                editing = null
                future = false
                message = "已保存"
            } catch (e: CancellationException) {
                throw e
            } catch (required: ConfirmationRequired) {
                pending = required.snapshot
            } catch (blocked: FixedEventSchedule.FutureExceptionExists) {
                message = "未修改系列。以下课次已有例外，请仅修改本次。\n" +
                    blocked.affected.joinToString("\n") { item ->
                        val detail = if (item.isCancelled) "已取消" else "改至 " + range(item.startsAt, item.endsAt)
                        "${item.originalDate}  $detail"
                    }
            } catch (_: java.time.format.DateTimeParseException) {
                message = "请按 YYYY-MM-DD 输入有效的重复结束日期。"
            } catch (_: NumberFormatException) {
                message = "提醒分钟数应为非负整数。"
            } catch (error: IllegalArgumentException) {
                message = error.message ?: "请核对输入。"
            } catch (_: Exception) {
                message = "保存失败，输入已保留，请重新核对日程后重试。"
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(jump) {
        if (jump != null) {
            editing = null
            future = false
            space = null
            date = day(jump)
            consumed()
        }
    }
    LaunchedEffect(date, weekView, space, revision) {
        slots = emptyList()
        sessions = emptyList()
        try {
            unresolved = calendar.unresolvedSeries()
            spaces = calendar.spaces()
            val until = first.plusDays(if (weekView) 7L else 1L)
            slots = calendar.between(first, until, space?.id)
            sessions = calendar.sessions(first, until, space?.id)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            message = "日程读取失败，请重新选择日期。"
        }
    }
    fun save(confirmed: FixedEventConfirmation?) {
        val selected = editing
        submit {
            val a = parseEventEditTime("$date $start", selected?.row?.startsAt, zone)
            val endDate = if (overnight) date.plusDays(1) else date
            val b = parseEventEditTime("$endDate $end", selected?.row?.endsAt, zone)
            start = clock(a)
            end = clock(b)
            if (selected == null) {
                calendar.create(title, a, b, space?.id, location,
                    if (weekly) extraDays + date.dayOfWeek.value else emptySet(),
                    until = if (weekly) LocalDate.parse(untilText.trim()) else null,
                    reminder = reminder.takeIf { it.isNotBlank() }?.toInt(), confirmed = confirmed)
                title = ""
                location = ""
            } else if (future) calendar.rescheduleFrom(selected, a, b, confirmed)
            else calendar.move(selected.series, selected.original, a, b, confirmed, selected)
        }
    }
    resolving?.let { item ->
        AlertDialog(onDismissRequest = { resolving = null },
            title = { Text("核对「" + item.title + "」的原时区") },
            text = {
                Column {
                    Text("请填写创建系列时的时区。确认后再显示该系列并恢复提醒。")
                    OutlinedTextField(zoneInput, { zoneInput = it }, singleLine = true,
                        label = { Text("原时区，例如 Asia/Shanghai") })
                }
            },
            confirmButton = {
                TextButton({
                    resolving = null
                    submit { calendar.confirmTimezone(item.id, zoneInput) }
                }, enabled = zoneInput.isNotBlank() && !busy) { Text("确认时区") }
            },
            dismissButton = { TextButton({ resolving = null }) { Text("稍后核对") } })
    }
    pending?.let { snapshot ->
        AlertDialog(onDismissRequest = { pending = null },
            title = { Text("与已有日程重叠") },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                snapshot.conflicts.forEach { Text(it.title + "  " + range(it.startsAt, it.endsAt)) }
            } },
            confirmButton = { TextButton({ pending = null; save(snapshot) }) { Text("仍然保存") } },
            dismissButton = { TextButton({ pending = null }) { Text("返回调整") } })
    }
    cancelling?.let { slot ->
        AlertDialog(onDismissRequest = { cancelling = null },
            title = { Text("取消这一次事件？") },
            text = { Text(slot.row.title + " · " + slot.original + "（原定日）\n其他课次不受影响。") },
            confirmButton = { TextButton({
                cancelling = null
                submit { calendar.cancel(slot.series, slot.original, slot) }
            }) { Text("确认取消") } },
            dismissButton = { TextButton({ cancelling = null }) { Text("保留") } })
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton({ date = date.minusDays(1) }, enabled = !busy && !future) { Text("前一天") }
            Text(date.toString())
            TextButton({ date = date.plusDays(1) }, enabled = !busy && !future) { Text("后一天") }
            TextButton({ weekView = !weekView }) { Text(if (weekView) "切换到日" else "切换到周") }
        }
        Row {
            TextButton({
                space = spaces.getOrNull(spaces.indexOf(space) + 1)
            }, enabled = !busy && editing == null && spaces.isNotEmpty()) {
                Text(space?.name ?: "全部工作区 · 新建独立事件")
            }
        }
        Text("显示时区 · " + zone.id, style = MaterialTheme.typography.bodySmall)
        unresolved.forEach { item ->
            TextButton({ zoneInput = ""; resolving = item }, enabled = !busy && editing == null) {
                Text("「" + item.title + "」暂未显示和提醒，点击核对原时区")
            }
        }
        val selected = editing
        if (selected == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, Modifier.weight(1f), label = { Text("事件标题") })
                OutlinedTextField(location, { location = it }, Modifier.weight(1f), label = { Text("地点") })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(weekly, { weekly = it })
                Text("每周重复   ")
                OutlinedTextField(reminder, { reminder = it }, label = { Text("提前分钟数（留空不提醒）") })
            }
            if (weekly) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    "一二三四五六日".forEachIndexed { index, label ->
                        val n = index + 1
                        FilterChip(
                            selected = n == date.dayOfWeek.value || n in extraDays,
                            onClick = { extraDays = if (n in extraDays) extraDays - n else extraDays + n },
                            enabled = n != date.dayOfWeek.value && !busy,
                            label = { Text("周$label") },
                        )
                    }
                }
                OutlinedTextField(untilText, { untilText = it }, label = { Text("重复至 YYYY-MM-DD（含当天）") })
            }
        } else {
            Text("改期 · " + selected.row.title + " · 原定 " + selected.original)
            if (selected.row.repeatWeekdays != null || selected.row.isOverride) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(future, { future = it; if (it) date = day(selected.row.startsAt) }, enabled = !busy)
                    Text("本次及后续课次一起调整时间（星期不变）")
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(start, { start = it }, Modifier.weight(1f).onFocusChanged {
                if (!it.isFocused) start = normalizeEventClock(start) ?: start
            }, singleLine = true, label = { Text("开始 HH:mm") })
            OutlinedTextField(end, { end = it }, Modifier.weight(1f).onFocusChanged {
                if (!it.isFocused) end = normalizeEventClock(end) ?: end
            }, singleLine = true, label = { Text("结束 HH:mm") })
        }
        Row {
            Checkbox(overnight, { overnight = it }, enabled = !busy)
            Text("次日结束", Modifier.align(Alignment.CenterVertically).padding(end = 12.dp))
            Button({ save(null) }, enabled = !busy) { Text(if (selected == null) "新增事件" else if (future) "保存本次及后续" else "保存本次改期") }
            if (selected != null) TextButton({ editing = null; future = false; message = "" }, enabled = !busy) { Text("放弃改期") }
        }
        Text(message)
        Text(if (weekView) "$first 至 ${first.plusDays(6)}" else date.toString(), style = MaterialTheme.typography.titleMedium)
        if (slots.isEmpty() && sessions.isEmpty()) Text("所选范围暂无安排")
        val timeline = slots.map { it.row.startsAt to it } + sessions.map { it.startsAt to it }
        timeline.sortedBy { it.first }.forEach { (_, entry) ->
            if (entry is WorkSessionEntity) {
                Text(range(entry.startsAt, entry.endsAt) + "  个人时段  " + entry.note.orEmpty())
                return@forEach
            }
            val slot = entry as EventSlot
            val row = slot.row
            val actualDay = day(row.startsAt)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(listOfNotNull(range(row.startsAt, row.endsAt), row.title,
                    spaces.find { it.id == row.workspaceId }?.name, slot.location,
                    slot.reminderAt?.let { "提醒 " + Instant.ofEpochMilli(it).atZone(zone).toLocalDate() + " " + clock(it) })
                    .joinToString("  "), Modifier.weight(1f))
                TextButton({
                    editing = slot
                    date = actualDay
                    start = clock(row.startsAt)
                    end = clock(row.endsAt)
                    overnight = day(row.endsAt) > actualDay
                    message = ""
                }, enabled = !busy && selected == null) { Text("改期") }
                TextButton({ cancelling = slot },
                    enabled = !busy && selected == null) { Text("取消本次") }
            }
        }
    }
}
