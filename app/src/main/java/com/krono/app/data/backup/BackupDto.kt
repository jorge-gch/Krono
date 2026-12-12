package com.krono.app.data.backup

import kotlinx.serialization.Serializable

@Serializable
data class BackupEnvelopeDto(
    val schemaVersion: Int,
    val appVersion: String = "1.0.0",
    val exportedAtEpochMillis: Long = 0L,
    val exportZoneId: String = "UTC",
    val preferences: BackupPreferencesDto = BackupPreferencesDto(),
    val categories: List<BackupCategoryDto> = emptyList(),
    val tasks: List<BackupTaskDto> = emptyList(),
    val reminders: List<BackupReminderDto> = emptyList(),
)

@Serializable
data class BackupPreferencesDto(
    val userDisplayName: String = "",
    val themeMode: String = "SYSTEM",
    val useDynamicColor: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val defaultReminderHour: Int = 9,
    val defaultReminderMinute: Int = 0,
    val defaultReminderOffsetsMinutes: List<Int> = listOf(15, 0),
    val overdueNotificationsEnabled: Boolean = true,
    val overdueGraceMinutes: Int = 15,
    val defaultSnoozeMinutes: Int = 10,
    val persistentRepeatIntervalMinutes: Int = 15,
    val persistentMaxRepeats: Int = 5,
    val autoPersistentForUrgent: Boolean = true,
    val firstDayOfWeek: String = "MONDAY",
)

@Serializable
data class BackupCategoryDto(
    val id: Long,
    val name: String,
    val colorHex: Long,
    val iconName: String = "label",
    val isDefault: Boolean = false,
    val systemKey: String? = null,
    val sortOrder: Int = 0,
    val createdAtMillis: Long = 0L,
)

@Serializable
data class BackupTaskDto(
    val id: Long,
    val title: String,
    val description: String = "",
    val categoryId: Long? = null,
    val priority: String = "MEDIUM",
    val status: String = "PENDING",
    val dueDate: String? = null,
    val dueTime: String? = null,
    val isPersistentReminder: Boolean = false,
    val repeatIntervalMinutes: Int? = null,
    val maxRepeatCount: Int = 5,
    val overdueNotifiedAtMillis: Long? = null,
    val postponeCount: Int = 0,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)

@Serializable
data class BackupReminderDto(
    val taskId: Long,
    val kind: String,
    val offsetMinutes: Int = 0,
    val triggerAtEpochMillis: Long = 0L,
    val status: String = "SCHEDULED",
    val isPersistent: Boolean = false,
    val repeatIntervalMinutes: Int = 15,
    val maxRepeats: Int = 5,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
)
