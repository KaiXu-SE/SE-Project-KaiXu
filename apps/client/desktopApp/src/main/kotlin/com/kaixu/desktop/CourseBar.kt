package com.kaixu.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kaixu.storage.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val statuses = linkedMapOf<String?, String>(
    null to "全部状态", "TODO" to "待办", "IN_PROGRESS" to "进行中", "COMPLETED" to "已完成",
)

@Composable
internal fun CourseBar(
    store: GuestStore, courses: List<WorkspaceEntity>, filter: CourseFilter,
    count: Int?, enabled: Boolean, change: (CourseFilter) -> Unit,
) {
    val current = courses.firstOrNull { it.id == filter.courseId }
    var choosing by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick = { choosing = true }, enabled = enabled) {
                Text(current?.name ?: if (filter.courseId == null) "全部任务" else "重新选择课程",
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DropdownMenu(expanded = choosing, onDismissRequest = { choosing = false }) {
                DropdownMenuItem(text = { Text("全部任务") }, onClick = {
                    choosing = false
                    change(CourseFilter())
                })
                courses.forEach { course ->
                    DropdownMenuItem(text = { Text(course.name) }, onClick = {
                        choosing = false
                        change(CourseFilter(course.id))
                    })
                }
            }
        }
        TextButton(onClick = { creating = true }, enabled = enabled) { Text("新建课程") }
        TextButton(onClick = { editing = true }, enabled = enabled) {
            Text(statuses.getValue(filter.status) + (filter.due?.let { " · $it" } ?: " · 截止筛选"))
        }
        Text(count?.toString() ?: "…")
    }
    current?.description?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    if (creating) CourseForm(store, { creating = false }) {
        creating = false
        change(CourseFilter(it.id))
    }
    if (editing) FilterForm(filter, { editing = false }) {
        editing = false
        change(it)
    }
}

@Composable
private fun CourseForm(store: GuestStore, close: () -> Unit, created: (WorkspaceEntity) -> Unit) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!saving) close() },
        title = { Text("新建课程") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, enabled = !saving, singleLine = true, label = { Text("课程名称") })
                OutlinedTextField(description, { description = it }, enabled = !saving, label = { Text("简介（可选）") })
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(enabled = !saving, onClick = {
                if (saving) return@Button
                if (name.isBlank()) {
                    message = "请输入课程名称"
                    return@Button
                }
                saving = true
                scope.launch {
                    try {
                        created(store.createCourse(name, description))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        message = "保存失败，请检查课程是否重名或本机空间是否充足。"
                    } finally {
                        saving = false
                    }
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = close, enabled = !saving) { Text("取消") } },
    )
}

@Composable
private fun FilterForm(filter: CourseFilter, close: () -> Unit, apply: (CourseFilter) -> Unit) {
    var status by remember { mutableStateOf(filter.status) }
    var date by remember { mutableStateOf(filter.due?.toString().orEmpty()) }
    val day = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
    val invalid = date.isNotBlank() && day == null
    AlertDialog(
        onDismissRequest = close, title = { Text("筛选当前列表") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                statuses.forEach { (value, text) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = status == value, onClick = { status = value })
                        Text(text)
                    }
                }
                OutlinedTextField(date, { date = it }, singleLine = true, isError = invalid,
                    label = { Text("截止日 YYYY-MM-DD，留空不限") })
                if (invalid) Text("请填写有效日期", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(onClick = { apply(filter.copy(status = status, due = day)) }, enabled = !invalid) { Text("应用") }
        },
        dismissButton = { TextButton(onClick = { apply(CourseFilter(filter.courseId)) }) { Text("清除条件") } },
    )
}

@Composable
internal fun TaskDetails(store: GuestStore, task: TaskEntity, course: WorkspaceEntity?, close: () -> Unit) {
    val original = remember { task }
    var name by remember { mutableStateOf(task.title) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!saving) close() }, title = { Text("任务详情") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (course == null) Text(task.title) else {
                    OutlinedTextField(name, { name = it }, singleLine = true, enabled = !saving,
                        label = { Text("课程任务标题") })
                }
                Text(course?.name ?: if (task.workspaceId == null) "独立任务" else "其他工作区")
                Text(statuses[task.status] ?: task.status)
                task.description?.let { Text(it) }
                val deadline = task.deadlineAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDateTime().toString() }
                Text("截止　" + (deadline ?: task.deadlineDate ?: "未设"))
                Text("优先级　" + task.priority)
                task.estimatedMinutes?.let { Text("估时　$it 分钟") }
                Text("ID　" + task.id, style = MaterialTheme.typography.bodySmall)
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (course != null) Button(enabled = !saving && name.trim() != original.title, onClick = {
                if (saving) return@Button
                saving = true
                scope.launch {
                    try {
                        store.renameCourseTask(original, name)
                        close()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: IllegalArgumentException) {
                        message = "标题不能为空，最多 120 个 UTF-16 代码单元。"
                    } catch (_: Exception) {
                        message = "写入失败或记录已变化，请核对后再试。"
                    } finally {
                        saving = false
                    }
                }
            }) { Text("保存标题") }
        },
        dismissButton = { TextButton(onClick = close, enabled = !saving) { Text("关闭") } },
    )
}
