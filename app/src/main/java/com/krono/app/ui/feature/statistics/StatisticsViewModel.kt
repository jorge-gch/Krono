package com.krono.app.ui.feature.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.krono.app.core.time.ClockProvider
import com.krono.app.domain.model.StatisticsPeriod
import com.krono.app.domain.model.StatisticsSnapshot
import com.krono.app.domain.usecase.statistics.ObserveStatisticsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val observeStatisticsUseCase: ObserveStatisticsUseCase,
    private val clockProvider: ClockProvider,
) : ViewModel() {

    private data class QueryParams(
        val period: StatisticsPeriod = StatisticsPeriod.WEEK,
        val anchorDate: LocalDate? = null,
        val retryEpoch: Int = 0,
    )

    private data class SelectionState(
        val selectedDayIndex: Int? = null,
        val selectedWeekIndex: Int? = null,
    )

    private sealed interface SnapshotLoadState {
        data object Loading : SnapshotLoadState
        data class Content(val snapshot: StatisticsSnapshot) : SnapshotLoadState
        data class Error(val message: String) : SnapshotLoadState
    }

    private val queryParams = MutableStateFlow(QueryParams())
    private val selectionState = MutableStateFlow(SelectionState())

    private val snapshotLoadFlow: Flow<SnapshotLoadState> = combine(
        queryParams,
        clockProvider.currentDate,
    ) { params, today ->
        val safeAnchor = params.anchorDate?.takeIf { it.isBefore(today) }
        params.copy(anchorDate = safeAnchor)
    }.flatMapLatest { params ->
        observeStatisticsUseCase(
            period = params.period,
            anchorDate = params.anchorDate,
        )
            .map<StatisticsSnapshot, SnapshotLoadState> { SnapshotLoadState.Content(it) }
            .onStart { emit(SnapshotLoadState.Loading) }
            .catch { throwable ->
                emit(
                    SnapshotLoadState.Error(
                        throwable.message?.takeIf { it.isNotBlank() }
                            ?: "No se pudieron cargar las estadísticas.",
                    ),
                )
            }
    }

    val uiState: StateFlow<StatisticsUiState> = combine(
        snapshotLoadFlow,
        queryParams,
        selectionState,
        clockProvider.currentDate,
    ) { loadState, params, selection, today ->
        val snapshot = (loadState as? SnapshotLoadState.Content)?.snapshot
        val canGoNext = snapshot != null && snapshot.periodEnd.isBefore(today)
        val validDayIndex = selection.selectedDayIndex?.takeIf { idx ->
            snapshot != null && idx in snapshot.dailyCompletions.indices
        }
        val validWeekIndex = selection.selectedWeekIndex?.takeIf { idx ->
            snapshot != null && idx in snapshot.weeklyCompletions.indices
        }
        StatisticsUiState(
            isLoading = loadState is SnapshotLoadState.Loading,
            errorMessage = (loadState as? SnapshotLoadState.Error)?.message,
            selectedPeriod = params.period,
            anchorDate = params.anchorDate?.takeIf { it.isBefore(today) },
            today = today,
            canGoNext = canGoNext,
            isCurrentPeriod = !canGoNext,
            snapshot = snapshot,
            selectedDayIndex = validDayIndex,
            selectedWeekIndex = validWeekIndex,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = StatisticsUiState(today = clockProvider.today()),
    )

    fun onEvent(event: StatisticsUiEvent) {
        when (event) {
            is StatisticsUiEvent.SelectPeriod -> {
                queryParams.update { current ->
                    if (current.period == event.period && current.anchorDate == null) {
                        current
                    } else {
                        current.copy(
                            period = event.period,
                            anchorDate = null,
                        )
                    }
                }
                clearChartSelections()
            }

            StatisticsUiEvent.PreviousPeriod -> {
                val today = clockProvider.today()
                queryParams.update { current ->
                    val base = current.anchorDate?.takeIf { it.isBefore(today) } ?: today
                    val previousAnchor = when (current.period) {
                        StatisticsPeriod.WEEK -> base.minusWeeks(1)
                        StatisticsPeriod.MONTH_30_DAYS -> base.minusDays(MONTH_WINDOW_DAYS)
                    }
                    current.copy(anchorDate = previousAnchor)
                }
                clearChartSelections()
            }

            StatisticsUiEvent.NextPeriod -> {
                val today = clockProvider.today()
                val currentPeriodEnd = uiState.value.snapshot?.periodEnd
                queryParams.update { current ->
                    val activeAnchor = current.anchorDate ?: return@update current
                    val candidateAnchor = when (current.period) {
                        StatisticsPeriod.WEEK -> activeAnchor.plusWeeks(1)
                        StatisticsPeriod.MONTH_30_DAYS -> activeAnchor.plusDays(MONTH_WINDOW_DAYS)
                    }
                    val reachesCurrentPeriod = if (currentPeriodEnd != null) {
                        val nextPeriodEnd = when (current.period) {
                            StatisticsPeriod.WEEK -> currentPeriodEnd.plusWeeks(1)
                            StatisticsPeriod.MONTH_30_DAYS -> currentPeriodEnd.plusDays(MONTH_WINDOW_DAYS)
                        }
                        !nextPeriodEnd.isBefore(today)
                    } else {
                        !candidateAnchor.isBefore(today)
                    }
                    current.copy(
                        anchorDate = if (reachesCurrentPeriod) null else candidateAnchor,
                    )
                }
                clearChartSelections()
            }

            StatisticsUiEvent.ResetToCurrentPeriod -> {
                queryParams.update { it.copy(anchorDate = null) }
                clearChartSelections()
            }

            is StatisticsUiEvent.SelectDayPoint -> {
                selectionState.update { current ->
                    val toggled = if (event.index != null && current.selectedDayIndex == event.index) {
                        null
                    } else {
                        event.index
                    }
                    current.copy(selectedDayIndex = toggled)
                }
            }

            is StatisticsUiEvent.SelectWeekPoint -> {
                selectionState.update { current ->
                    val toggled = if (event.index != null && current.selectedWeekIndex == event.index) {
                        null
                    } else {
                        event.index
                    }
                    current.copy(selectedWeekIndex = toggled)
                }
            }

            StatisticsUiEvent.Retry -> {
                queryParams.update { it.copy(retryEpoch = it.retryEpoch + 1) }
            }
        }
    }

    private fun clearChartSelections() {
        selectionState.value = SelectionState()
    }

    companion object {
        private const val MONTH_WINDOW_DAYS = 30L
    }
}
