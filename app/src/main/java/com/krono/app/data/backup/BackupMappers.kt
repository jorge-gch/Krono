package com.krono.app.data.backup

import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.domain.model.BackupPayload
import com.krono.app.domain.model.BackupPreferencesSnapshot
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskReminder
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.ThemeMode
import com.krono.app.domain.model.UserPreferences
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

fun UserPreferences.toBackupSnapshot(): BackupPreferencesSnapshot = BackupPreferencesSnapshot(
    userDisplayName = userDisplayName,
    themeMode = themeMode,
    useDynamicColor = useDynamicColor,
    notificationsEnabled = notificationsEnabled,
    defaultReminderHour = defaultReminderHour,
    defaultReminderMinute = defaultReminderMinute,
    defaultReminderOffsetsMinutes = defaultReminderOffsetsMinutes,
    overdueNotificationsEnabled = overdueNotificationsEnabled,
    overdueGraceMinutes = overdueGraceMinutes,
    defaultSnoozeMinutes = defaultSnoozeMinutes,
    persistentRepeatIntervalMinutes = persistentRepeatIntervalMinutes,
    persistentMaxRepeats = persistentMaxRepeats,
    autoPersistentForUrgent = autoPersistentForUrgent,
    firstDayOfWeek = firstDayOfWeek,
)

fun BackupPayload.toDto(): BackupEnvelopeDto = BackupEnvelopeDto(
    schemaVersion = schemaVersion,
    appVersion = appVersion,
    exportedAtEpochMillis = exportedAtEpochMillis,
    exportZoneId = exportZoneId,
    preferences = BackupPreferencesDto(
        userDisplayName = preferences.userDisplayName,
        themeMode = preferences.themeMode.name,
        useDynamicColor = preferences.useDynamicColor,
        notificationsEnabled = preferences.notificationsEnabled,
        defaultReminderHour = preferences.defaultReminderHour,
        defaultReminderMinute = preferences.defaultReminderMinute,
        defaultReminderOffsetsMinutes = preferences.defaultReminderOffsetsMinutes,
        overdueNotificationsEnabled = preferences.overdueNotificationsEnabled,
        overdueGraceMinutes = preferences.overdueGraceMinutes,
        defaultSnoozeMinutes = preferences.defaultSnoozeMinutes,
        persistentRepeatIntervalMinutes = preferences.persistentRepeatIntervalMinutes,
        persistentMaxRepeats = preferences.persistentMaxRepeats,
        autoPersistentForUrgent = preferences.autoPersistentForUrgent,
        firstDayOfWeek = preferences.firstDayOfWeek.name,
    ),
    categories = categories.map { category ->
        BackupCategoryDto(
            id = category.id,
            name = category.name,
            colorHex = category.colorHex,
            iconName = category.iconName,
            isDefault = category.isDefault,
            systemKey = category.systemKey,
            sortOrder = category.sortOrder,
            createdAtMillis = category.createdAtMillis,
        )
    },
    tasks = tasks.map { task ->
        BackupTaskDto(
            id = task.id,
            title = task.title,
            description = task.description,
            categoryId = task.categoryId,
            priority = task.priority.name,
            status = task.status.name,
            dueDate = task.dueDate?.let(DateTimeFormatters::formatIsoDate),
            dueTime = task.dueTime?.let(DateTimeFormatters::formatIsoTime),
            isPersistentReminder = task.isPersistentReminder,
            repeatIntervalMinutes = task.repeatIntervalMinutes,
            maxRepeatCount = task.maxRepeatCount,
            overdueNotifiedAtMillis = task.overdueNotifiedAtMillis,
            postponeCount = task.postponeCount,
            completedAtMillis = task.completedAtMillis,
            createdAtMillis = task.createdAtMillis,
            updatedAtMillis = task.updatedAtMillis,
        )
    },
    reminders = reminders.map { reminder ->
        BackupReminderDto(
            taskId = reminder.taskId,
            kind = reminder.kind.name,
            offsetMinutes = reminder.offsetMinutes,
            triggerAtEpochMillis = reminder.triggerAtEpochMillis,
            status = reminder.status.name,
            isPersistent = reminder.isPersistent,
            repeatIntervalMinutes = reminder.repeatIntervalMinutes,
            maxRepeats = reminder.maxRepeats,
            createdAtMillis = reminder.createdAtMillis,
            updatedAtMillis = reminder.updatedAtMillis,
        )
    },
)

fun BackupEnvelopeDto.toDomain(): BackupPayload = BackupPayload(
    schemaVersion = schemaVersion,
    appVersion = appVersion,
    exportedAtEpochMillis = exportedAtEpochMillis,
    exportZoneId = exportZoneId,
    preferences = BackupPreferencesSnapshot(
        userDisplayName = preferences.userDisplayName.trim(),
        themeMode = ThemeMode.valueOf(preferences.themeMode.trim().uppercase()),
        useDynamicColor = preferences.useDynamicColor,
        notificationsEnabled = preferences.notificationsEnabled,
        defaultReminderHour = preferences.defaultReminderHour,
        defaultReminderMinute = preferences.defaultReminderMinute,
        defaultReminderOffsetsMinutes = preferences.defaultReminderOffsetsMinutes.filter { it >= 0 }.distinct(),
        overdueNotificationsEnabled = preferences.overdueNotificationsEnabled,
        overdueGraceMinutes = preferences.overdueGraceMinutes.coerceIn(1, 180),
        defaultSnoozeMinutes = preferences.defaultSnoozeMinutes.coerceIn(1, 120),
        persistentRepeatIntervalMinutes = preferences.persistentRepeatIntervalMinutes.coerceIn(5, 120),
        persistentMaxRepeats = preferences.persistentMaxRepeats.coerceIn(1, 20),
        autoPersistentForUrgent = preferences.autoPersistentForUrgent,
        firstDayOfWeek = DayOfWeek.valueOf(preferences.firstDayOfWeek.trim().uppercase()),
    ),
    categories = categories.map { dto ->
        Category(
            id = dto.id,
            name = dto.name.trim(),
            colorHex = dto.colorHex,
            iconName = dto.iconName.trim().ifEmpty { Category.DEFAULT_ICON_NAME },
            isDefault = dto.isDefault,
            systemKey = dto.systemKey?.trim()?.takeIf { it.isNotEmpty() },
            sortOrder = dto.sortOrder,
            createdAtMillis = dto.createdAtMillis,
        )
    },
    tasks = tasks.map { dto ->
        Task(
            id = dto.id,
            title = dto.title.trim(),
            description = dto.description.trim(),
            categoryId = dto.categoryId,
            priority = TaskPriority.valueOf(dto.priority.trim().uppercase()),
            status = TaskStatus.valueOf(dto.status.trim().uppercase()),
            dueDate = dto.dueDate?.let { LocalDate.parse(it, DateTimeFormatters.ISO_DATE) },
            dueTime = dto.dueTime?.let { LocalTime.parse(it, DateTimeFormatters.ISO_TIME) },
            dueAtEpochMillis = null,
            isPersistentReminder = dto.isPersistentReminder,
            repeatIntervalMinutes = dto.repeatIntervalMinutes,
            maxRepeatCount = dto.maxRepeatCount.coerceIn(1, 20),
            overdueNotifiedAtMillis = dto.overdueNotifiedAtMillis,
            snoozedUntilEpochMillis = null,
            postponeCount = dto.postponeCount.coerceAtLeast(0),
            completedAtMillis = dto.completedAtMillis,
            createdAtMillis = dto.createdAtMillis,
            updatedAtMillis = dto.updatedAtMillis,
        )
    },
    reminders = reminders.map { dto ->
        TaskReminder(
            id = 0L,
            taskId = dto.taskId,
            kind = ReminderKind.valueOf(dto.kind.trim().uppercase()),
            offsetMinutes = dto.offsetMinutes.coerceAtLeast(0),
            triggerAtEpochMillis = dto.triggerAtEpochMillis,
            status = ReminderStatus.valueOf(dto.status.trim().uppercase()),
            isPersistent = dto.isPersistent,
            repeatIntervalMinutes = dto.repeatIntervalMinutes.coerceIn(5, 120),
            repeatCount = 0,
            maxRepeats = dto.maxRepeats.coerceIn(1, 20),
            snoozeCount = 0,
            scheduleVersion = 1,
            lastFiredAtEpochMillis = null,
            createdAtMillis = dto.createdAtMillis,
            updatedAtMillis = dto.updatedAtMillis,
        )
    },
)
