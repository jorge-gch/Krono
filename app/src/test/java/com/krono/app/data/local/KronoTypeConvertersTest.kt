package com.krono.app.data.local

import com.google.common.truth.Truth.assertThat
import com.krono.app.data.local.database.KronoTypeConverters
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskStatus
import org.junit.Test

class KronoTypeConvertersTest {

    private val converters = KronoTypeConverters()

    @Test
    fun taskPriority_roundTripAndFallback() {
        TaskPriority.entries.forEach { priority ->
            val weight = converters.fromTaskPriority(priority)
            assertThat(converters.toTaskPriority(weight)).isEqualTo(priority)
        }
        assertThat(converters.toTaskPriority(999)).isEqualTo(TaskPriority.MEDIUM)
    }

    @Test
    fun taskStatus_roundTripAndFallback() {
        TaskStatus.entries.forEach { status ->
            val raw = converters.fromTaskStatus(status)
            assertThat(converters.toTaskStatus(raw)).isEqualTo(status)
        }
        assertThat(converters.toTaskStatus("UNKNOWN")).isEqualTo(TaskStatus.PENDING)
    }

    @Test
    fun reminderKind_roundTripAndFallback() {
        ReminderKind.entries.forEach { kind ->
            val raw = converters.fromReminderKind(kind)
            assertThat(converters.toReminderKind(raw)).isEqualTo(kind)
        }
        assertThat(converters.toReminderKind("UNKNOWN")).isEqualTo(ReminderKind.AT_DUE)
    }

    @Test
    fun reminderStatus_roundTripAndFallback() {
        ReminderStatus.entries.forEach { status ->
            val raw = converters.fromReminderStatus(status)
            assertThat(converters.toReminderStatus(raw)).isEqualTo(status)
        }
        assertThat(converters.toReminderStatus("UNKNOWN")).isEqualTo(ReminderStatus.SCHEDULED)
    }
}
