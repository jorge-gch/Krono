package com.krono.app.domain.usecase.settings

import com.krono.app.core.common.AppResult
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.repository.BackupRepository
import com.krono.app.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

class ExportDataUseCase @Inject constructor(
    private val backupRepository: BackupRepository,
    private val settingsRepository: SettingsRepository,
    private val clockProvider: ClockProvider,
) {

    suspend operator fun invoke(appVersion: String): AppResult<String> = try {
        val result = backupRepository.exportToJson(appVersion)
        if (result is AppResult.Success) {
            settingsRepository.updateLastBackupEpochMillis(clockProvider.nowMillis())
        }
        result
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        AppResult.Error("No se pudo exportar la copia de seguridad.", e)
    }
}
