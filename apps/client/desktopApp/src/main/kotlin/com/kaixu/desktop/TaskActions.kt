package com.kaixu.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.sqlite.SQLiteException
import com.kaixu.storage.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal enum class Action(val label: String) {
    COMPLETE("确认完成"), RESTORE("恢复为待办"), ESTIMATE("修改剩余估时"), DELETE("删除任务")
}

@Composable
internal fun TaskActions(task: TaskEntity, ops: GuestTaskActions) {
    var expanded by remember { mutableStateOf(false) }
    var selected by remember(task.id) { mutableStateOf<Action?>(null) }
    val done = task.status == "COMPLETED"
    Box {
        TextButton(onClick = { expanded = true }) { Text(if (done) "已完成 ▾" else "操作 ▾") }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
            val actions = if (done) listOf(Action.RESTORE, Action.DELETE)
                else listOf(Action.COMPLETE, Action.ESTIMATE, Action.DELETE)
            actions.forEach { item ->
                DropdownMenuItem(text = { Text(item.label) }, onClick = { expanded = false; selected = item })
            }
        }
    }
    selected?.let { action ->
        key(task.id, action) { ActionDialog(task, ops, action) { selected = null } }
    }
}

internal class TaskActionState(
    private val task: TaskEntity,
    private val ops: GuestTaskActions,
    private val action: Action,
) {
    var preview by mutableStateOf<CompleteTaskResult.NeedsFutureSessionDecision?>(null)
        private set
    private var original by mutableStateOf<PersonalEstimateEntity?>(null)
    var minutes by mutableStateOf("")
    var cancel by mutableStateOf(false)
    var ready by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var retry by mutableStateOf(false)
        private set
    val value get() = minutes.toIntOrNull()?.takeIf { it in 0..100_000 }
    val clearing get() = minutes.isBlank() && original?.minutes != null
    val canSubmit get() = ready && !busy && (action != Action.ESTIMATE || value != null || clearing)

    suspend fun load() {
        try {
            if (action == Action.COMPLETE) preview = ops.preview(task)
            if (action == Action.ESTIMATE) {
                original = ops.estimate(task)
                minutes = original?.minutes?.toString().orEmpty()
            }
            ready = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "无法读取任务，请检查工作区状态后重试。"
        }
    }

    // 仅写入成功后关闭。重试仍走事务内的权限、版本和时段清单复核。
    suspend fun submit(): Boolean {
        if (!canSubmit) return false
        busy = true
        retry = false
        error = null
        try {
            when (action) {
                Action.COMPLETE -> {
                    val policy = if (cancel) FutureSessionPolicy.CANCEL_FUTURE else FutureSessionPolicy.KEEP_FUTURE
                    val result = ops.complete(requireNotNull(preview), policy)
                    if (result is CompleteTaskResult.NeedsFutureSessionDecision) {
                        preview = result
                        cancel = false
                        return false
                    }
                }
                Action.ESTIMATE -> ops.saveEstimate(task, value, original)
                Action.RESTORE -> ops.restore(task)
                Action.DELETE -> ops.delete(task)
            }
            ready = false
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (changed: EstimateChanged) {
            original = changed.latest
            val latest = changed.latest?.minutes?.let { "$it 分钟" } ?: "未填写"
            error = "当前估时已更新为$latest。已保留你的输入，请核对后再保存。"
        } catch (_: SQLiteException) {
            retry = true
            error = "写入失败，原操作已保留。请重试。"
        } catch (_: Exception) {
            ready = false
            preview = null
            original = null
            minutes = ""
            cancel = false
            error = "任务状态或访问权限可能已变化，请返回核对。"
        } finally {
            busy = false
        }
        return false
    }
}

@Composable
private fun ActionDialog(task: TaskEntity, ops: GuestTaskActions, action: Action, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    val state = remember(task.id, ops, action) { TaskActionState(task, ops, action) }
    LaunchedEffect(state) { state.load() }
    val ready = state.ready
    val busy = state.busy
    val error = state.error
    val preview = state.preview
    val cancel = state.cancel
    val retry = state.retry
    val canSubmit = state.canSubmit
    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Text(if (ready) preview?.task?.title ?: task.title else action.label, maxLines = 2) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (ready) when (action) {
                    Action.COMPLETE -> preview?.let { plan ->
                        val format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())
                        fun range(s: WorkSessionEntity) = format.format(Instant.ofEpochMilli(s.startsAt)) +
                            " 至 " + format.format(Instant.ofEpochMilli(s.endsAt))
                        Text("完成后保留历史时段。")
                        if (plan.refreshed) Text("任务或时段有变化，请按最新安排重新确认。",
                            color = MaterialTheme.colorScheme.error)
                        if (plan.running.isNotEmpty()) Text("进行中 · 截至确认时刻")
                        plan.running.forEach { Text(range(it)) }
                        val sessions = plan.futureSessions
                        if (sessions.isNotEmpty()) {
                            Text("未来时段 · ${sessions.size} 段")
                            sessions.forEach { Text(range(it)) }
                            Row {
                                for (release in listOf(false, true)) {
                                    FilterChip(selected = cancel == release, enabled = !busy,
                                        onClick = { state.cancel = release }, modifier = Modifier.weight(1f),
                                        label = { Text(if (release) "取消未来时段" else "保留未来时段") })
                                }
                            }
                        }
                        CompletionImpact(plan, cancel)
                    }
                    Action.ESTIMATE -> OutlinedTextField(state.minutes, { state.minutes = it }, enabled = !busy,
                        singleLine = true, label = { Text("本人剩余估时（分钟）") },
                        isError = state.value == null && state.minutes.isNotBlank(),
                        supportingText = { Text("请输入 0 至 100000 分钟。清空已有数值可移除估时。") })
                    Action.RESTORE -> Text("恢复到待办后可以重新排期。已取消或截短的时段保持现状。")
                    Action.DELETE -> Text("删除后无法恢复此任务。已有时段将解除关联，保留时间和本人备注。")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                scope.launch { if (state.submit()) close() }
            }, enabled = canSubmit, modifier = Modifier.widthIn(min = 84.dp)) {
                Text(when {
                    busy -> "保存中…"
                    retry -> "重试"
                    action == Action.ESTIMATE && state.clearing -> "清空估时"
                    else -> action.label
                })
            }
        },
        dismissButton = { TextButton(onClick = close, enabled = !busy) { Text("返回") } },
    )
}

@Composable
private fun CompletionImpact(decision: CompleteTaskResult.NeedsFutureSessionDecision, cancel: Boolean) {
    val sessions = decision.futureSessions
    val locked = sessions.count { it.isLocked }
    val impact = buildList {
        if (cancel) {
            if (locked > 0) add("含 $locked 段已锁定安排")
            add("将取消 ${sessions.size} 段，恢复任务时不会重建")
        } else if (sessions.isNotEmpty()) add("时段将保留在我的日历中")
        decision.focus?.let { timer ->
            val affected = cancel && sessions.any { it.id == timer.workSessionId }
            add(when {
                affected -> "当前专注将中断"
                timer.status == "PAUSED" -> "专注仍为暂停状态"
                else -> "当前专注将继续计时"
            })
        }
    }
    if (impact.isNotEmpty()) Text(impact.joinToString("，") + "。", style = MaterialTheme.typography.bodySmall)
}
