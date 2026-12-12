package com.krono.app.domain.model

enum class ReminderStatus {
    SCHEDULED,
    FIRED,
    DISMISSED,
    CANCELLED;

    companion object {
        fun fromName(name: String): ReminderStatus =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SCHEDULED
    }
}
