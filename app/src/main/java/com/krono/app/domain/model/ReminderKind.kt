package com.krono.app.domain.model

enum class ReminderKind {
    BEFORE_DUE,
    AT_DUE,
    OVERDUE;

    companion object {
        fun fromName(name: String): ReminderKind =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: AT_DUE
    }
}
