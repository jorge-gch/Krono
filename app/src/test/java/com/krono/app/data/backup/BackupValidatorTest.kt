package com.krono.app.data.backup

import com.google.common.truth.Truth.assertThat
import com.krono.app.core.common.AppResult
import com.krono.app.domain.model.BackupPayload
import org.junit.Test

class BackupValidatorTest {

    private val serializer = BackupJsonSerializer()
    private val validator = BackupValidator(serializer)

    @Test
    fun rejectsEmptyCorruptFutureSchemaAndOrphanReminders() {
        assertThat(validator.validateAndParse("   ")).isInstanceOf(AppResult.Error::class.java)
        assertThat(validator.validateAndParse("{not-valid-json")).isInstanceOf(AppResult.Error::class.java)

        val futureSchema = serializer.encode(
            BackupEnvelopeDto(schemaVersion = BackupPayload.CURRENT_SCHEMA_VERSION + 1),
        )
        assertThat(validator.validateAndParse(futureSchema)).isInstanceOf(AppResult.Error::class.java)

        val orphanReminder = serializer.encode(
            BackupEnvelopeDto(
                schemaVersion = 1,
                tasks = listOf(BackupTaskDto(id = 1L, title = "Válida")),
                reminders = listOf(BackupReminderDto(taskId = 999L, kind = "AT_DUE")),
            ),
        )
        assertThat(validator.validateAndParse(orphanReminder)).isInstanceOf(AppResult.Error::class.java)

        val badDate = serializer.encode(
            BackupEnvelopeDto(
                schemaVersion = 1,
                tasks = listOf(BackupTaskDto(id = 1L, title = "Fecha mala", dueDate = "20-05-2026")),
            ),
        )
        assertThat(validator.validateAndParse(badDate)).isInstanceOf(AppResult.Error::class.java)
    }

    @Test
    fun acceptsValidBackupPayload() {
        val raw = serializer.encode(
            BackupEnvelopeDto(
                schemaVersion = 1,
                categories = listOf(BackupCategoryDto(id = 1L, name = "Personal", colorHex = 0xFF6366F1L, isDefault = true, systemKey = "PERSONAL")),
                tasks = listOf(BackupTaskDto(id = 10L, title = "Comprar pan", categoryId = 1L, dueDate = "2026-06-01", dueTime = "18:00")),
                reminders = listOf(BackupReminderDto(taskId = 10L, kind = "BEFORE_DUE", offsetMinutes = 15)),
            ),
        )

        val result = validator.validateAndParse(raw)
        assertThat(result).isInstanceOf(AppResult.Success::class.java)
        val payload = (result as AppResult.Success).data
        assertThat(payload.tasks).hasSize(1)
        assertThat(payload.reminders).hasSize(1)
    }
}
