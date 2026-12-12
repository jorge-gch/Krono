package com.krono.app.ui.feature.statistics

import androidx.compose.runtime.Immutable
import com.krono.app.domain.model.StatisticsPeriod
import com.krono.app.domain.model.StatisticsSnapshot
import java.time.LocalDate
import kotlin.math.roundToInt

@Immutable
data class StatisticsUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val selectedPeriod: StatisticsPeriod = StatisticsPeriod.WEEK,
    val anchorDate: LocalDate? = null,
    val today: LocalDate = LocalDate.now(),
    val canGoNext: Boolean = false,
    val isCurrentPeriod: Boolean = true,
    val snapshot: StatisticsSnapshot? = null,
    val selectedDayIndex: Int? = null,
    val selectedWeekIndex: Int? = null,
) {
    val isEmpty: Boolean
        get() = !isLoading && errorMessage == null && snapshot != null &&
            snapshot.totalPendingCount == 0 &&
            snapshot.totalCompletedCount == 0 &&
            snapshot.categoryStats.isEmpty() &&
            snapshot.weeklyCompletions.all { it.completedCount == 0 }

    val completionRate: Float?
        get() = snapshot?.completionRate

    val completionPercentLabel: String
        get() = completionRate?.let { "${(it * 100f).roundToInt()}%" } ?: "—"
}

sealed interface StatisticsUiEvent {
    data class SelectPeriod(val period: StatisticsPeriod) : StatisticsUiEvent
    data object PreviousPeriod : StatisticsUiEvent
    data object NextPeriod : StatisticsUiEvent
    data object ResetToCurrentPeriod : StatisticsUiEvent
    data class SelectDayPoint(val index: Int?) : StatisticsUiEvent
    data class SelectWeekPoint(val index: Int?) : StatisticsUiEvent
    data object Retry : StatisticsUiEvent
}
