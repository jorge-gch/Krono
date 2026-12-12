package com.krono.app.data.local.database

import androidx.room.migration.Migration

object Migrations {
    /**
     * Explicit Room schema migrations. Destructive fallback is intentionally forbidden in production
     * so offline user data is never lost across app updates.
     */
    val ALL: Array<Migration> = emptyArray()
}
