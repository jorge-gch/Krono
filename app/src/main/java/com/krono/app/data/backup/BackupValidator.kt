package com.krono.app.data.backup

import com.krono.app.core.common.AppResult
import com.krono.app.core.common.DateTimeFormatters
import com.krono.app.domain.model.BackupPayload
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.Task
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskStatus
import com.krono.app.domain.model.ThemeMode
import com.krono.app.domain.model.UserPreferences
import com.krono.app.domain.usecase.category.SaveCategoryUseCase
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupValidator @Inject constructor(
    private val serializer: BackupJsonSerializer,
) {

    fun validateAndParse(rawJson: String): AppResult<BackupPayload> {
        if (rawJson.isBlank()) {
            return AppResult.Error("El archivo de copia de seguridad está vacío.")
        }
        val sizeBytes = rawJson.toByteArray(Charsets.UTF_8).size.toLong()
        if (sizeBytes > BackupPayload.MAX_BACKUP_BYTES) {
            return AppResult.Error("El archivo excede el tamaño máximo permitido (20 MB).")
        }

        val dto = try {
            serializer.decode(rawJson)
        } catch (e: Exception) {
            return AppResult.Error("El archivo JSON no es válido o está corrupto.", e)
        }

        if (dto.schemaVersion > BackupPayload.CURRENT_SCHEMA_VERSION) {
            return AppResult.Error(
                "Este archivo requiere una versión más reciente de Krono (esquema v${dto.schemaVersion}).",
            )
        }
        if (dto.schemaVersion < 1) {
            return AppResult.Error("Versión de esquema inválida en el respaldo.")
        }

        validatePreferences(dto.preferences)?.let { return AppResult.Error(it) }
        validateCategories(dto.categories)?.let { return AppResult.Error(it) }
        validateTasks(dto.tasks)?.let { return AppResult.Error(it) }
        validateReminders(dto.reminders, dto.tasks)?.let { return AppResult.Error(it) }

        return try {
            AppResult.Success(dto.toDomain())
        } catch (e: Exception) {
            AppResult.Error("No se pudieron interpretar los datos del respaldo.", e)
        }
    }

    private fun validatePreferences(prefs: BackupPreferencesDto): String? {
        if (prefs.defaultReminderHour !in 0..23 || prefs.defaultReminderMinute !in 0..59) {
            return "El horario habitual de recordatorios en el respaldo no es válido."
        }
        if (runCatching { ThemeMode.valueOf(prefs.themeMode.trim().uppercase()) }.isFailure) {
            return "Tema desconocido en el respaldo: ${prefs.themeMode}."
        }
        val firstDay = runCatching { DayOfWeek.valueOf(prefs.firstDayOfWeek.trim().uppercase()) }.getOrNull()
        if (firstDay == null || firstDay !in UserPreferences.SUPPORTED_FIRST_DAYS_OF_WEEK) {
            return "Primer día de la semana no válido en el respaldo: ${prefs.firstDayOfWeek}."
        }
        if (prefs.defaultReminderOffsetsMinutes.any { it < 0 }) {
            return "Los intervalos de recordatorio del respaldo contienen valores negativos."
        }
        return null
    }

    private fun validateCategories(categories: List<BackupCategoryDto>): String? {
        val seenIds = mutableSetOf<Long>()
        for (cat in categories) {
            if (cat.id <= 0L || !seenIds.add(cat.id)) {
                return "El respaldo contiene identificadores de categoría inválidos o duplicados."
            }
            val trimmed = cat.name.trim()
            if (trimmed.isEmpty() || trimmed.length > SaveCategoryUseCase.MAX_CATEGORY_NAME_LENGTH) {
                return "El respaldo contiene una categoría con nombre inválido."
            }
        }
        return null
    }

    private fun validateTasks(tasks: List<BackupTaskDto>): String? {
        val seenIds = mutableSetOf<Long>()
        for (task in tasks) {
            if (task.id <= 0L || !seenIds.add(task.id)) {
                return "El respaldo contiene identificadores de tarea inválidos o duplicados."
            }
            val trimmedTitle = task.title.trim()
            if (trimmedTitle.isEmpty() || trimmedTitle.length > Task.MAX_TITLE_LENGTH) {
                return "El respaldo contiene una tarea con título inválido."
            }
            if (task.description.trim().length > Task.MAX_DESCRIPTION_LENGTH) {
                return "El respaldo contiene una tarea con descripción demasiado larga."
            }
            if (runCatching { TaskPriority.valueOf(task.priority.trim().uppercase()) }.isFailure) {
                return "Prioridad inválida en tarea '${trimmedTitle}': ${task.priority}."
            }
            if (runCatching { TaskStatus.valueOf(task.status.trim().uppercase()) }.isFailure) {
                return "Estado inválido en tarea '${trimmedTitle}': ${task.status}."
            }
            if (task.dueDate != null &&
                runCatching { LocalDate.parse(task.dueDate, DateTimeFormatters.ISO_DATE) }.isFailure
            ) {
                return "Fecha inválida en tarea '${trimmedTitle}': ${task.dueDate}."
            }
            if (task.dueTime != null &&
                runCatching { LocalTime.parse(task.dueTime, DateTimeFormatters.ISO_TIME) }.isFailure
            ) {
                return "Hora inválida en tarea '${trimmedTitle}': ${task.dueTime}."
            }
        }
        return null
    }

    private fun validateReminders(
        reminders: List<BackupReminderDto>,
        tasks: List<BackupTaskDto>,
    ): String? {
        val validTaskIds = tasks.map { it.id }.toSet()
        for (reminder in reminders) {
            if (reminder.taskId !in validTaskIds) {
                return "El respaldo contiene un recordatorio asociado a una tarea inexistente (taskId=${reminder.taskId})."
            }
            if (runCatching { ReminderKind.valueOf(reminder.kind.trim().uppercase()) }.isFailure) {
                return "Tipo de recordatorio inválido en el respaldo: ${reminder.kind}."
            }
            if (runCatching { ReminderStatus.valueOf(reminder.status.trim().uppercase()) }.isFailure) {
                return "Estado de recordatorio inválido en el respaldo: ${reminder.status}."
            }
            if (reminder.offsetMinutes < 0) {
                return "El respaldo contiene un recordatorio con offset negativo."
            }
        }
        return null
    }
}
