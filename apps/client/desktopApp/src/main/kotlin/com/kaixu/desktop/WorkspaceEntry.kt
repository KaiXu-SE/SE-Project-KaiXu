package com.kaixu.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalUriHandler
import com.kaixu.storage.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val localTime = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())
private fun time(value: Long) = localTime.format(Instant.ofEpochMilli(value))
private fun TaskEntity.dueLabel() = deadlineAt?.let(::time) ?: deadlineDate ?: "无截止"

@Composable
internal fun WorkspaceEntry(store: GuestStore) {
    var open by remember { mutableStateOf(false) }
    FilledTonalButton(onClick = { open = true }) { Text("工作区") }
    if (open) WorkspaceBrowser(store) { open = false }
}

@Composable
private fun WorkspaceBrowser(store: GuestStore, close: () -> Unit) {
    var failed by remember { mutableStateOf(false) }
    val directory by remember(store) {
        store.personalDirectory.catch { failed = true }
    }.collectAsState(initial = emptyList())
    var archived by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    val state = if (archived) "ARCHIVED" else "ACTIVE"
    val workspace = directory.find { it.id == selected }
    if (failed) {
        AlertDialog(onDismissRequest = close, title = { Text("工作区读取失败") },
            confirmButton = { TextButton(onClick = close) { Text("关闭后重试") } })
    } else if (adding) {
        WorkspaceForm(store, directory, null, { adding = false }) {
            archived = false
            selected = it
            adding = false
        }
    } else if (workspace != null) {
        key(workspace.id) {
            OverviewDialog(store, directory, workspace, { selected = null }) { selected = it }
        }
    } else {
        val rows = directory.filter { it.status == state }
        AlertDialog(
            onDismissRequest = close,
            title = { Text(if (archived) "已归档工作区" else "个人工作区") },
            text = {
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 340.dp)) {
                    if (rows.isEmpty()) item { Text(if (archived) "暂无归档记录" else "新建项目后可添加文本和链接资料。") }
                    items(rows, key = { it.id }) { row ->
                        TextButton(onClick = { selected = row.id }) {
                            Text((if (row.kind == "PROJECT") "项目　" else "课程　") + row.name)
                        }
                    }
                }
            },
            confirmButton = { Button(onClick = { adding = true }) { Text("新建项目") } },
            dismissButton = {
                TextButton(onClick = { archived = !archived }) { Text(if (archived) "返回活动目录" else "查看归档") }
                TextButton(onClick = close) { Text("关闭") }
            },
        )
    }
}

@Composable
private fun OverviewDialog(
    store: GuestStore, directory: List<WorkspaceEntity>, workspace: WorkspaceEntity,
    back: () -> Unit, navigate: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val archived = workspace.status == "ARCHIVED"
    var failed by remember { mutableStateOf(false) }
    val data by remember(store, workspace.id) {
        store.overview(workspace.id).catch { failed = true }
    }.collectAsState(initial = null)
    var edit by remember { mutableStateOf<WorkspaceEntity?>(null) }
    var resource by remember { mutableStateOf<ResourceEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var taskId by remember { mutableStateOf<String?>(null) }
    var eventId by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<WorkspaceEntity?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val view = data
    val original = edit
    val target = confirm
    if (original != null) {
        WorkspaceForm(store, directory, original, { edit = null }) { edit = null }
        return
    }
    if (creating || resource != null) {
        ResourceForm(store, workspace, resource) { creating = false; resource = null }
        return
    }
    if (target != null) {
        AlertDialog(
            onDismissRequest = { if (!saving) confirm = null },
            title = { Text(if (archived) "恢复工作区？" else "归档工作区？") },
            text = { Text(if (error) "状态已变化或保存失败，请返回目录核对。" else
                "仅修改「${target.name}」的状态。归档后资料只读，关联工作区的状态不变。") },
            confirmButton = {
                Button(enabled = !saving, onClick = {
                    if (saving) return@Button
                    saving = true
                    scope.launch {
                        try {
                            store.setArchived(target, !archived)
                            back()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            error = true
                        } finally {
                            saving = false
                        }
                    }
                }) { Text("确认") }
            },
            dismissButton = { TextButton(enabled = !saving, onClick = { confirm = null }) { Text("取消") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = back, title = { Text(workspace.name + if (archived) " · 归档只读" else "") },
        text = {
            if (failed || view == null) Text(if (failed) "读取失败，请返回目录后重试" else "读取工作区…")
            else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                workspace.description?.let { Text(it) }
                if (!archived) TextButton(onClick = { edit = workspace }) { Text("编辑工作区") }
                directory.find { it.id == workspace.linkedCourseId }?.let { course ->
                    TextButton(onClick = { navigate(course.id) }) { Text("关联课程　" + course.name) }
                }
                directory.filter { it.linkedCourseId == workspace.id && it.status == "ACTIVE" }.forEach { project ->
                    TextButton(onClick = { navigate(project.id) }) { Text("关联项目　" + project.name) }
                }
                Text("未完成 ${view.unfinished.size}　·　近期截止", style = MaterialTheme.typography.titleMedium)
                val deadlines = view.deadlines(ZoneId.systemDefault())
                val dueIds = deadlines.mapTo(mutableSetOf()) { it.id }
                val ordered = deadlines + view.tasks.filterNot { it.id in dueIds }
                if (ordered.isEmpty()) Text("暂无任务")
                ordered.forEach { task ->
                    TextButton(onClick = { taskId = if (taskId == task.id) null else task.id }) {
                        Text(task.title + "　" + task.dueLabel())
                    }
                    if (taskId == task.id) {
                        Text("ID　" + task.id)
                        Text("状态　" + task.status + "　优先级　" + task.priority)
                        task.description?.let { Text(it) }
                    }
                }
                Text("固定事件", style = MaterialTheme.typography.titleMedium)
                if (view.events.isEmpty()) Text("暂无固定事件")
                view.events.forEach { event ->
                    TextButton(onClick = { eventId = if (eventId == event.id) null else event.id }) {
                        Text(time(event.startsAt) + "　" + event.title)
                    }
                    if (eventId == event.id) {
                        Text("ID　" + event.id)
                        Text("结束　" + time(event.endsAt))
                        event.description?.let { Text(it) }
                    }
                }
                Text("工作区资料", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(query, { query = it }, label = { Text("按名称查找") }, singleLine = true)
                val matches = view.search(query)
                if (matches.isEmpty()) Text("没有匹配的资料")
                matches.forEach { row ->
                    TextButton(onClick = { resource = row }) { Text(row.name) }
                }
                if (!archived) TextButton(onClick = { creating = true }) { Text("添加资料") }
            }
        },
        confirmButton = { Button(onClick = back) { Text("返回目录") } },
        dismissButton = {
            TextButton(onClick = { error = false; confirm = workspace }) { Text(if (archived) "恢复" else "归档") }
        },
    )
}

@Composable
private fun WorkspaceForm(
    store: GuestStore, directory: List<WorkspaceEntity>, original: WorkspaceEntity?,
    close: () -> Unit, saved: (String) -> Unit,
) {
    var name by remember { mutableStateOf(original?.name.orEmpty()) }
    var description by remember { mutableStateOf(original?.description.orEmpty()) }
    var courseId by remember { mutableStateOf(original?.linkedCourseId) }
    var menu by remember { mutableStateOf(false) }
    EditForm(if (original == null) "新建个人项目" else "编辑工作区", close,
        save = { saved(store.saveWorkspace(name, description, courseId, original)) },
    ) { enabled ->
        OutlinedTextField(name, { name = it }, enabled = enabled, singleLine = true, label = { Text("名称") })
        OutlinedTextField(description, { description = it }, enabled = enabled, label = { Text("简介（可选）") })
        if (original?.kind != "COURSE") Box {
            TextButton(enabled = enabled, onClick = { menu = true }) {
                Text("关联课程　" + (directory.find { it.id == courseId }?.name ?: "独立项目"))
            }
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("独立项目") }, onClick = { courseId = null; menu = false })
                directory.filter { it.kind == "COURSE" && it.status == "ACTIVE" }.forEach { row ->
                    DropdownMenuItem(text = { Text(row.name) }, onClick = { courseId = row.id; menu = false })
                }
            }
        }
    }
}

@Composable
private fun ResourceForm(
    store: GuestStore, workspace: WorkspaceEntity, original: ResourceEntity?, close: () -> Unit,
) {
    var name by remember { mutableStateOf(original?.name.orEmpty()) }
    var description by remember { mutableStateOf(original?.description.orEmpty()) }
    var content by remember { mutableStateOf(original?.url ?: original?.textContent.orEmpty()) }
    var kind by remember { mutableStateOf(original?.kind ?: "TEXT") }
    val readOnly = workspace.status == "ARCHIVED"
    val uriHandler = LocalUriHandler.current
    var linkError by remember { mutableStateOf(false) }
    EditForm(if (readOnly) "资料 · 只读" else "工作区资料", close, readOnly, save = {
        store.saveResource(workspace.id, name, kind, content, description, original)
        close()
    }) { enabled ->
        if (original == null) Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(kind == "TEXT", { kind = "TEXT" }, enabled = enabled)
            Text("文本")
            RadioButton(kind == "LINK", { kind = "LINK" }, enabled = enabled)
            Text("链接")
        }
        if (readOnly) {
            SelectionContainer { Column { Text(name); Text(content); Text(description) } }
        } else {
            OutlinedTextField(name, { name = it }, enabled = enabled, singleLine = true, label = { Text("资料名称") })
            OutlinedTextField(content, { content = it }, enabled = enabled, label = { Text(if (kind == "TEXT") "文本" else "链接") })
            OutlinedTextField(description, { description = it }, enabled = enabled, label = { Text("说明（可选）") })
        }
        val link = original?.url
        if (link != null && link == content && isResourceLink(link)) {
            TextButton(onClick = {
                linkError = runCatching { uriHandler.openUri(link) }.isFailure
            }) { Text("在浏览器中打开") }
            if (linkError) Text("链接打开失败，请检查浏览器设置。")
        }
    }
}

@Composable
private fun EditForm(
    title: String, close: () -> Unit, readOnly: Boolean = false,
    save: suspend () -> Unit, content: @Composable (Boolean) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) close() }, title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content(!busy)
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (!readOnly) Button(enabled = !busy, onClick = {
                if (busy) return@Button
                busy = true
                scope.launch {
                    try {
                        save()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IllegalArgumentException) {
                        message = e.message ?: "请检查填写内容"
                    } catch (_: Exception) {
                        message = "保存失败，请核对是否重名、已归档或记录已变化。"
                    } finally {
                        busy = false
                    }
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = close) { Text(if (readOnly) "关闭" else "取消") } },
    )
}
