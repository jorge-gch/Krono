package com.krono.app.domain.repository

import com.krono.app.core.common.AppResult
import com.krono.app.domain.model.BackupImportSummary
import com.krono.app.domain.model.BackupPayload

interface BackupRepository {
    suspend fun exportToJson(appVersion: String): AppResult<String>
    suspend fun validateBackupJson(rawJson: String): AppResult<BackupPayload>
    suspend fun importFromJson(rawJson: String): AppResult<BackupImportSummary>
}
