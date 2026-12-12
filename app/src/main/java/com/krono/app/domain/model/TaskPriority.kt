package com.krono.app.domain.model

enum class TaskPriority(val weight: Int) {
    LOW(0),
    MEDIUM(1),
    HIGH(2),
    URGENT(3);

    companion object {
        fun fromWeight(weight: Int): TaskPriority =
            entries.firstOrNull { it.weight == weight } ?: MEDIUM

        fun fromName(name: String): TaskPriority =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
    }
}
