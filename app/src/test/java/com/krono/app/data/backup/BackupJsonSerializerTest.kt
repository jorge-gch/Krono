package com.krono.app.data.backup

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BackupJsonSerializerTest {

    private val serializer = BackupJsonSerializer()

    @Test
    fun encodeAndDecode_roundTripPreservesAllFieldsAndIgnoresUnknownKeys() {
        val original = BackupEnvelopeDto(
            schemaVersion = 1,
            appVersion = "1.0.0",
            exportedAtEpochMillis = 1_765_478_400_000L,
            exportZoneId = "America/Bogota",
            preferences = BackupPreferencesDto(
                userDisplayName = "Jorge",
                themeMode = "DARK",
                defaultReminderHour = 8,
                defaultReminderMinute = 30,
                defaultReminderOffsetsMinutes = listOf(30, 15, 0),
                firstDayOfWeek = "SUNDAY",
            ),
            categories = listOf(
                BackupCategoryDto(
                    id = 1L,
                    name = "Personal",
                    colorHex = 0xFF6366F1L,
                    iconName = "person",
                    isDefault = true,
                    systemKey = "PERSONAL",
                ),
            ),
            tasks = listOf(
                BackupTaskDto(
                    id = 10L,
                    title = "Estudiar",
                    description = "Repasar Room",
                    categoryId = 1L,
                    priority = "HIGH",
                    status = "PENDING",
                    dueDate = "2026-06-10",
                    dueTime = "09:00",
                    isPersistentReminder = true,
                ),
            ),
            reminders = listOf(
                BackupReminderDto(
                    taskId = 10L,
                    kind = "AT_DUE",
                    offsetMinutes = 0,
                    status = "SCHEDULED",
                    isPersistent = true,
                ),
            ),
        )

        val encoded = serializer.encode(original)
        val decoded = serializer.decode(encoded)

        assertThat(decoded).isEqualTo(original)

        // Forward compatibility with extra unknown keys
        val withExtraField = encoded.replaceFirst("{", "{\"futureMeta\": true,")
        assertThat(serializer.decode(withExtraField)).isEqualTo(original)
    }
}
