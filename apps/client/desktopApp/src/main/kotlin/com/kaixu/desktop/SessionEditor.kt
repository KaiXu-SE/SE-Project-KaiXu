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
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

private val minute = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT)

private fun display(time: Long, zone: ZoneId) = minute.format(Instant.ofEpochMilli(time).atZone(zone))

internal fun parseSession(
    taskId: String, start: String, end: String, editing: WorkSessionEntity?, zone: ZoneId,
): SessionDraft {
    fun parse(text: String, original: Long?): Long {
        if (original != null && display(original, zone) == text) return original
        val local = try {
            LocalDateTime.parse(text.trim(), minute)
        } catch (_: DateTimeParseException) {
            throw IllegalArgumentException("请按 年-月-日 时:分 填写有效日期和时间。")
        }
        val offset = requireNotNull(zone.rules.getValidOffsets(local).singleOrNull()) {
            "该时间因时区切换而不存在或重复，请另选时间。"
        }
        return local.toInstant(offset).toEpochMilli()
    }
    val from = parse(start, editing?.startsAt)
    val to = parse(end, editing?.endsAt)
    require(to > from) { "结束时间须晚于开始时间。" }
    return SessionDraft(taskId, from, to, editing)
}

@Composable
internal fun SessionEditor(sessions: GuestSessions, task: TaskEntity, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    var slots by remember { mutableStateOf<List<WorkSessionEntity>?>(null) }
    var editing by remember { mutableStateOf<WorkSessionEntity?>(null) }
    var cancelling by remember { mutableStateOf<WorkSessionEntity?>(null) }
    var start by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }
    var warning by remember { mutableStateOf<ScheduleWarning?>(null) }
    var overlaps by remember(warning) { mutableStateOf(false) }
    var overdue by remember(warning) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var form by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    LaunchedEffect(form, cancelling) { scroll.scrollTo(0) }

    fun reset() {
        form = false
        start = ""
        end = ""
        editing = null
        cancelling = null
        warning = null
        error = null
    }

    fun submit(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                action()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                error = "操作失败，请检查任务和时段状态后重新打开排期。"
            } finally {
                busy = false
            }
        }
    }

    suspend fun reload() {
        slots = null
        slots = sessions.forTask(task.id)
    }

    LaunchedEffect(task.id) { submit { reload() } }

    fun save() {
        val draft = try {
            parseSession(task.id, start, end, editing, zone)
        } catch (invalid: IllegalArgumentException) {
            error = invalid.message
            return
        }
        val confirmation = warning?.confirm(overlaps, overdue)
        submit {
            when (val result = sessions.save(draft, confirmation, zone)) {
                is ScheduleWarning -> warning = result
                is SavedSession -> {
                    reset()
                    reload()
                }
            }
        }
    }

    val cancel = cancelling
    val available = task.status in listOf("TODO", "IN_PROGRESS")
    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Text(task.title, maxLines = 2) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("个人排期 · $zone", style = MaterialTheme.typography.labelMedium)
                when {
                    cancel != null -> {
                        Text("确定取消这个工作时段？")
                        Text(display(cancel.startsAt, zone) + " 至 " + display(cancel.endsAt, zone))
                    }
                    form -> {
                        OutlinedTextField(start, { start = it; warning = null; error = null },
                            enabled = !busy, singleLine = true, label = { Text("开始") })
                        OutlinedTextField(end, { end = it; warning = null; error = null },
                            enabled = !busy, singleLine = true, label = { Text("结束") })
                        warning?.let { review ->
                            for (item in review.conflicts) {
                                val kind = if (item.kind == ConflictKind.EVENT) "固定事件" else "工作时段"
                                Text("$kind · " + item.title)
                                Text(display(item.start, zone) + " 至 " + display(item.end, zone))
                            }
                            if (review.conflicts.isNotEmpty()) {
                                Consent("保留重叠时段", overlaps, !busy) { overlaps = it }
                            }
                            review.deadline?.let {
                                val due = review.deadlineDate ?: display(it, zone)
                                Text("安排超过任务截止时间 $due")
                                Consent("保留超期安排，任务截止不变", overdue, !busy) { overdue = it }
                            }
                        }
                    }
                    slots == null -> if (busy) Text("正在读取…")
                    else -> {
                        if (slots.isNullOrEmpty()) Text("还没有工作时段。")
                        for (row in slots.orEmpty()) {
                            Text(display(row.startsAt, zone) + " 至 " + display(row.endsAt, zone))
                            if (row.status == "PLANNED" && !row.isLocked && row.syncState == "LOCAL_ONLY") {
                                Row {
                                    TextButton(enabled = available && !busy, onClick = {
                                        form = true
                                        editing = row
                                        start = display(row.startsAt, zone)
                                        end = display(row.endsAt, zone)
                                    }) { Text("改期") }
                                    TextButton(enabled = !busy, onClick = { cancelling = row }) { Text("取消时段") }
                                }
                            } else Text("只读")
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = { if (form || cancel != null) reset() else close() }) {
                Text(if (form || cancel != null) "返回" else "关闭")
            }
        },
        confirmButton = {
            when {
                cancel != null -> Button(enabled = !busy, onClick = {
                    submit {
                        sessions.cancel(cancel)
                        reset()
                        reload()
                    }
                }) { Text("确认取消") }
                form -> Button(
                    enabled = !busy && (warning == null || warning?.confirm(overlaps, overdue) != null),
                    onClick = ::save,
                ) { Text(if (warning == null) "保存" else "确认保存") }
                slots == null -> TextButton(enabled = !busy, onClick = { submit { reload() } }) { Text("重试") }
                else -> Button(enabled = !busy && available, onClick = {
                    form = true
                    val next = ZonedDateTime.now(zone).withSecond(0).withNano(0).plusMinutes(1)
                    start = minute.format(next)
                    end = minute.format(next.plusHours(1))
                }) { Text("新增时段") }
            }
        },
    )
}

@Composable
private fun Consent(label: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, change, enabled = enabled)
        Text(label)
    }
}
