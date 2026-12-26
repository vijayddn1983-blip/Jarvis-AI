package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val role: String, // "user", "assistant", "system"
    val content: String,
    val languageTag: String = "en",
    val planTitle: String? = null,
    val planStepsJson: String? = null,
    val toolName: String? = null,
    val statusBadge: String? = null,
    val isVoiceInput: Boolean = false,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "task_executions")
data class TaskExecutionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val commandText: String,
    val planTitle: String,
    val stepsSummary: String,
    val toolName: String,
    val status: String, // "SUCCESS", "FAILED", "PENDING_CONFIRM", "CANCELLED", "BLOCKED"
    val detail: String,
    val isVoiceInput: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val triggerAtMillis: Long,
    val createdAt: Long = System.currentTimeMillis(),
    val isDone: Boolean = false,
    val alarmScheduled: Boolean = false
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "memory_items")
data class MemoryItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val memoryKey: String,
    val memoryValue: String,
    val updatedAt: Long = System.currentTimeMillis()
)
