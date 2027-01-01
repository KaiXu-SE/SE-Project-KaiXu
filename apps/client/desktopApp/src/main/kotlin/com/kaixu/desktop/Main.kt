package com.kaixu.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.kaixu.storage.GuestStore
import com.kaixu.storage.GuestCalendar
import com.kaixu.desktop.presentation.ui.scheduling.FixedEventReminderHost
import com.kaixu.storage.TaskEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.awt.Dimension
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val ink = Color(0xFF172D35)
private val teal = Color(0xFF006D61)
private val muted = Color(0xFF54686E)
private val paper = Color(0xFFF4F7F6)
private val timestamp = DateTimeFormatter.ofPattern("MM/dd  HH:mm").withZone(ZoneId.systemDefault())

fun main() = application {
    val state = rememberWindowState(width = 860.dp, height = 630.dp)
    Window(onCloseRequest = ::exitApplication, title = "开序 · KaiXu", state = state) {
        window.minimumSize = Dimension(540, 420)
        MaterialTheme(colorScheme = lightColorScheme(primary = teal, background = paper, onSurface = ink)) {
            Surface(Modifier.fillMaxSize(), color = paper) {
                GuestWindow()
            }
        }
    }
}

@Composable
private fun GuestWindow() {
    var attempt by remember { mutableStateOf(0) }
    var graph by remember { mutableStateOf<AppGraph?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(attempt) {
        failed = false
        try {
            AppGraph.open().use {
                graph = it
                awaitCancellation()
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Exception) {
            System.err.println("Guest storage unavailable: " + error.javaClass.simpleName)
            failed = true
        }
    }
    val current = graph
    if (current != null) {
        val calendar = remember(current) { GuestCalendar(current.guest, ZoneId.systemDefault()) }
        var jump by remember(current) { mutableStateOf<Long?>(null) }
        Box(Modifier.fillMaxSize()) {
            var showCalendar by remember { mutableStateOf(false) }
            Column {
                Row(Modifier.padding(horizontal = 20.dp)) {
                    TextButton(onClick = { showCalendar = false }, enabled = showCalendar) { Text("任务") }
                    TextButton(onClick = { showCalendar = true }, enabled = !showCalendar) { Text("固定事件") }
                }
                if (showCalendar) CalendarPanel(calendar, jump) { jump = null } else TaskList(current.guest)
            }
            FixedEventReminderHost(calendar) {
                jump = it.startsAt
                showCalendar = true
            }
        }
    } else {
        Column(Modifier.padding(40.dp), verticalArrangement = Arrangement.Center) {
            if (failed) {
                Text("无法打开访客数据", style = MaterialTheme.typography.headlineSmall)
                Text("请检查本机目录权限、磁盘空间和应用版本。请保留原数据库文件。", Modifier.padding(vertical = 16.dp))
                Button(onClick = { attempt++ }) { Text("重试") }
            } else {
                Text("正在打开本机任务…")
            }
        }
    }
}

@Composable
private fun TaskList(store: GuestStore) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var readFailed by remember { mutableStateOf(false) }
    val rows by remember(store) {
        store.tasks.catch { readFailed = true }
    }.collectAsState(initial = null)

    fun save() {
        if (saving || readFailed) return
        saving = true
        error = null
        scope.launch {
            try {
                store.addTask(title)
                title = ""
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: IllegalArgumentException) {
                error = "标题不能为空，最多 120 个 UTF-16 代码单元。"
            } catch (_: Exception) {
                error = "未能保存到本机，请检查磁盘空间后重试。"
            } finally {
                saving = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().background(ink).padding(horizontal = 32.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("开序", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("KaiXu", Modifier.padding(start = 10.dp), color = Color(0xFFA6DBCB))
            Spacer(Modifier.weight(1f))
            Text("访客空间  ·  仅保存在本机", color = Color.White, fontSize = 13.sp)
        }
        Column(Modifier.padding(horizontal = 32.dp, vertical = 24.dp)) content@{
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("我的任务", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                rows?.let { Text(it.size.toString(), Modifier.padding(start = 12.dp), color = teal) }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; error = null },
                    enabled = !saving && !readFailed,
                    singleLine = true,
                    placeholder = { Text("输入任务标题，按回车保存") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).onPreviewKeyEvent {
                        if (it.key != Key.Enter) false else {
                            if (it.type == KeyEventType.KeyDown) save()
                            true
                        }
                    },
                )
                Spacer(Modifier.width(12.dp))
                Button(
                    onClick = ::save,
                    enabled = !saving && !readFailed && title.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(54.dp),
                ) { Text(if (saving) "保存中…" else "添加任务") }
            }
            if (readFailed) Text("任务读取失败，请关闭应用后重新打开。", color = MaterialTheme.colorScheme.error)
            error?.let { Text(it, Modifier.padding(bottom = 12.dp), color = MaterialTheme.colorScheme.error) }
            val tasks = rows ?: return@content
            if (tasks.isEmpty() && !readFailed) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("还没有任务，添加第一件要做的事吧。", color = muted)
                }
            }
            var selected by remember { mutableStateOf<String?>(null) }
            tasks.find { it.id == selected }?.let { task ->
                key(task.id) { SessionEditor(store.sessions, task) { selected = null } }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(tasks, key = { it.id }) { TaskRow(it) { selected = it.id } }
            }
        }
    }
}

@Composable
private fun TaskRow(task: TaskEntity, onSchedule: () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = Color.White) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(teal, RoundedCornerShape(4.dp)))
            Text(task.title, Modifier.weight(1f).padding(horizontal = 14.dp), fontWeight = FontWeight.Medium)
            Text(timestamp.format(Instant.ofEpochMilli(task.createdAt)), color = muted, fontSize = 13.sp)
            TextButton(onClick = onSchedule) { Text("排期") }
        }
    }
}
