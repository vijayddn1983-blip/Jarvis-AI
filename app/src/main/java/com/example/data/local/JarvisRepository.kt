package com.example.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

class JarvisRepository(
    private val dao: JarvisDao,
    private val preferences: JarvisPreferences
) {
    val messages: Flow<List<ChatMessageEntity>> = dao.observeMessages()
    val tasks: Flow<List<TaskExecutionEntity>> = dao.observeTasks()
    val reminders: Flow<List<ReminderEntity>> = dao.observeReminders()
    val notes: Flow<List<NoteEntity>> = dao.observeNotes()
    val memories: Flow<List<MemoryItemEntity>> = dao.observeMemories()
    val settings: StateFlow<JarvisSettings> = preferences.settings

    fun updateSettings(transform: (JarvisSettings) -> JarvisSettings) = preferences.update(transform)

    suspend fun getRecentMessages(limit: Int = 14): List<ChatMessageEntity> =
        dao.getRecentMessages(limit).reversed()

    suspend fun addMessage(message: ChatMessageEntity): Long = dao.insertMessage(message)
    suspend fun clearMessages() = dao.clearMessages()

    suspend fun logTask(task: TaskExecutionEntity): Long = dao.insertTask(task)
    suspend fun deleteTask(id: Long) = dao.deleteTaskById(id)
    suspend fun clearTasks() = dao.clearTasks()

    suspend fun getActiveReminders(): List<ReminderEntity> = dao.getActiveReminders()
    suspend fun addReminder(reminder: ReminderEntity): Long = dao.insertReminder(reminder)
    suspend fun updateReminder(reminder: ReminderEntity) = dao.updateReminder(reminder)
    suspend fun deleteReminder(id: Long) = dao.deleteReminderById(id)
    suspend fun deleteRemindersMatching(query: String): Int = dao.deleteRemindersMatching(query)

    suspend fun getRecentNotes(): List<NoteEntity> = dao.getRecentNotes()
    suspend fun addNote(note: NoteEntity): Long = dao.insertNote(note)
    suspend fun updateNote(note: NoteEntity) = dao.updateNote(note)
    suspend fun deleteNote(id: Long) = dao.deleteNoteById(id)
    suspend fun deleteNotesMatching(query: String): Int = dao.deleteNotesMatching(query)

    suspend fun getAllMemories(): List<MemoryItemEntity> = dao.getAllMemories()
    suspend fun upsertMemory(key: String, value: String) {
        val cleanKey = key.trim()
        val cleanValue = value.trim()
        if (cleanKey.isBlank() || cleanValue.isBlank()) return
        val existing = dao.findMemoryByKey(cleanKey)
        if (existing != null) {
            dao.updateMemory(
                existing.copy(
                    memoryValue = cleanValue,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            dao.insertMemory(
                MemoryItemEntity(
                    memoryKey = cleanKey,
                    memoryValue = cleanValue,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteMemory(id: Long) = dao.deleteMemoryById(id)
    suspend fun clearMemories() = dao.clearMemories()
}
