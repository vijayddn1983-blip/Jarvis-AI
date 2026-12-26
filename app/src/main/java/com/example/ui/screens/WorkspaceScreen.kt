package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.MemoryItemEntity
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.TaskExecutionEntity
import com.example.ui.components.GlassHudCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.AbyssBackground
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.HudOutline
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.HudTextPrimary
import com.example.ui.theme.HudTextSecondary
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.SurfaceLayerMid
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val HUB_TABS = listOf("Tasks", "Reminders", "Notes", "Memory")

@Composable
fun WorkspaceScreen(
    tasks: List<TaskExecutionEntity>,
    reminders: List<ReminderEntity>,
    notes: List<NoteEntity>,
    memories: List<MemoryItemEntity>,
    onDeleteTask: (Long) -> Unit,
    onClearTasks: () -> Unit,
    onAddReminder: (String, Int) -> Unit,
    onToggleReminder: (ReminderEntity) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onAddMemory: (String, String) -> Unit,
    onDeleteMemory: (Long) -> Unit,
    onClearMemories: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AbyssBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Personal Hub",
                        style = MaterialTheme.typography.headlineSmall,
                        color = HudTextPrimary
                    )
                    Text(
                        text = "Local Room storage • Full user control",
                        style = MaterialTheme.typography.labelSmall,
                        color = HudTextMuted
                    )
                }
                if (selectedTab == 0 && tasks.isNotEmpty()) {
                    IconButton(
                        onClick = onClearTasks,
                        modifier = Modifier.testTag("clear_tasks_button")
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear task history", tint = HudTextSecondary)
                    }
                }
                if (selectedTab == 3 && memories.isNotEmpty()) {
                    IconButton(
                        onClick = onClearMemories,
                        modifier = Modifier.testTag("clear_memories_button")
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear memories", tint = HudTextSecondary)
                    }
                }
            }

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                HUB_TABS.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = HUB_TABS.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = ArcCyanContainer,
                            activeContentColor = ArcCyan,
                            inactiveContainerColor = AbyssBackground,
                            inactiveContentColor = HudTextSecondary,
                            activeBorderColor = ArcCyan.copy(alpha = 0.6f),
                            inactiveBorderColor = HudOutline
                        ),
                        modifier = Modifier.testTag("hub_tab_${label.lowercase()}")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }

            when (selectedTab) {
                0 -> TasksList(tasks = tasks, onDelete = onDeleteTask)
                1 -> RemindersList(reminders = reminders, onToggle = onToggleReminder, onDelete = onDeleteReminder)
                2 -> NotesList(notes = notes, onDelete = onDeleteNote)
                3 -> MemoriesList(memories = memories, onDelete = onDeleteMemory)
            }
        }

        if (selectedTab != 0) {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = ArcCyan,
                contentColor = AbyssBackground,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp)
                    .testTag("hub_add_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add item")
            }
        }
    }

    if (showAddDialog) {
        when (selectedTab) {
            1 -> AddReminderDialog(
                onDismiss = { showAddDialog = false },
                onSave = { title, mins ->
                    onAddReminder(title, mins)
                    showAddDialog = false
                }
            )
            2 -> AddNoteDialog(
                onDismiss = { showAddDialog = false },
                onSave = { title, content ->
                    onAddNote(title, content)
                    showAddDialog = false
                }
            )
            3 -> AddMemoryDialog(
                onDismiss = { showAddDialog = false },
                onSave = { key, value ->
                    onAddMemory(key, value)
                    showAddDialog = false
                }
            )
        }
    }
}

@Composable
private fun TasksList(tasks: List<TaskExecutionEntity>, onDelete: (Long) -> Unit) {
    if (tasks.isEmpty()) {
        EmptyHubState(Icons.Rounded.History, "No automation history yet", "Commands you run via voice or chat will be logged here with status.")
        return
    }
    val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        items(tasks, key = { it.id }) { task ->
            GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.planTitle, style = MaterialTheme.typography.titleSmall, color = HudTextPrimary)
                        Text(
                            text = "${task.toolName} • ${fmt.format(Date(task.timestamp))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = HudTextMuted
                        )
                    }
                    StatusPill(badge = task.status)
                    IconButton(onClick = { onDelete(task.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete log", tint = HudTextMuted, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("\"${task.commandText}\"", style = MaterialTheme.typography.bodyMedium, color = ArcCyan)
                if (task.stepsSummary.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(task.stepsSummary, style = MaterialTheme.typography.labelSmall, color = HudTextSecondary)
                }
                Spacer(Modifier.height(4.dp))
                Text(task.detail, style = MaterialTheme.typography.bodyMedium, color = HudTextSecondary)
            }
        }
    }
}

@Composable
private fun RemindersList(
    reminders: List<ReminderEntity>,
    onToggle: (ReminderEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
    if (reminders.isEmpty()) {
        EmptyHubState(Icons.Rounded.NotificationsActive, "No reminders scheduled", "Say \"5 minute baad yaad dilana\" or tap + to add one.")
        return
    }
    val fmt = SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault())
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        items(reminders, key = { it.id }) { item ->
            GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = item.isDone,
                        onCheckedChange = { onToggle(item) },
                        colors = CheckboxDefaults.colors(checkedColor = StatusEmerald, uncheckedColor = ArcCyan)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (item.isDone) HudTextMuted else HudTextPrimary
                        )
                        Text(
                            text = fmt.format(Date(item.triggerAtMillis)) + if (item.alarmScheduled) " • Alert ON" else " • Saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (item.alarmScheduled) ArcCyan else HudTextMuted
                        )
                    }
                    IconButton(onClick = { onDelete(item.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete reminder", tint = StatusCrimson.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesList(notes: List<NoteEntity>, onDelete: (Long) -> Unit) {
    if (notes.isEmpty()) {
        EmptyHubState(Icons.Rounded.StickyNote2, "No notes yet", "Ask Jarvis to take a note or tap + to save one locally.")
        return
    }
    val fmt = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        items(notes, key = { it.id }) { note ->
            GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(note.title, style = MaterialTheme.typography.titleMedium, color = HudTextPrimary)
                        Text(fmt.format(Date(note.updatedAt)), style = MaterialTheme.typography.labelSmall, color = HudTextMuted)
                    }
                    IconButton(onClick = { onDelete(note.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete note", tint = StatusCrimson.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(note.content, style = MaterialTheme.typography.bodyLarge, color = HudTextSecondary, maxLines = 6, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun MemoriesList(memories: List<MemoryItemEntity>, onDelete: (Long) -> Unit) {
    if (memories.isEmpty()) {
        EmptyHubState(Icons.Rounded.Psychology, "Memory is empty", "Tell Jarvis facts like \"Remember I prefer Hindi replies\" or add one below.")
        return
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        items(memories, key = { it.id }) { memory ->
            GlassHudCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(memory.memoryKey.uppercase(), style = MaterialTheme.typography.labelMedium, color = ArcCyan)
                        Spacer(Modifier.height(2.dp))
                        Text(memory.memoryValue, style = MaterialTheme.typography.bodyLarge, color = HudTextPrimary)
                    }
                    IconButton(onClick = { onDelete(memory.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Forget memory", tint = StatusCrimson.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyHubState(icon: ImageVector, title: String, subtitle: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ArcCyan.copy(alpha = 0.55f), modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = HudTextPrimary)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = HudTextSecondary)
    }
}

@Composable
private fun AddReminderDialog(onDismiss: () -> Unit, onSave: (String, Int) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("5") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceLayerMid,
        title = { Text("New Reminder", color = HudTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("What should I remind you?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit) },
                    label = { Text("Minutes from now") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, minutes.toIntOrNull()?.coerceAtLeast(1) ?: 5) },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = AbyssBackground)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = HudTextPrimary) } }
    )
}

@Composable
private fun AddNoteDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceLayerMid,
        title = { Text("New Note", color = HudTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Content") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, content) },
                enabled = title.isNotBlank() || content.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = AbyssBackground)
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = HudTextPrimary) } }
    )
}

@Composable
private fun AddMemoryDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var key by rememberSaveable { mutableStateOf("") }
    var value by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceLayerMid,
        title = { Text("Add Memory", color = HudTextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = key, onValueChange = { key = it }, label = { Text("Topic (e.g. City, Language)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = value, onValueChange = { value = it }, label = { Text("Detail to remember") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(key, value) },
                enabled = key.isNotBlank() && value.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = AbyssBackground)
            ) { Text("Remember") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = HudTextPrimary) } }
    )
}
