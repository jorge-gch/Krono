package com.krono.app.domain.model

enum class TaskStatus {
    PENDING,
    COMPLETED;

    companion object {
        fun fromName(name: String): TaskStatus =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PENDING
    }
}
