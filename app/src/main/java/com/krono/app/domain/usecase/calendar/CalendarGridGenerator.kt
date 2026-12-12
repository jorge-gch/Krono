package com.krono.app.domain.usecase.calendar

import com.krono.app.core.time.DateTimeCalculator
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

class CalendarGridGenerator @Inject constructor() {

    fun orderedWeekDays(firstDayOfWeek: DayOfWeek): List<DayOfWeek> =
        (0L until DAYS_IN_WEEK).map { offset -> firstDayOfWeek.plus(offset) }

    fun generateMonthGrid(
        yearMonth: YearMonth,
        firstDayOfWeek: DayOfWeek,
    ): List<LocalDate> {
        val firstOfMonth = yearMonth.atDay(1)
        val gridStart = DateTimeCalculator.startOfWeek(firstOfMonth, firstDayOfWeek)
        return (0L until MONTH_GRID_CELLS).map { offset -> gridStart.plusDays(offset) }
    }

    fun generateWeekDays(
        anchorDate: LocalDate,
        firstDayOfWeek: DayOfWeek,
    ): List<LocalDate> {
        val weekStart = DateTimeCalculator.startOfWeek(anchorDate, firstDayOfWeek)
        return (0L until DAYS_IN_WEEK).map { offset -> weekStart.plusDays(offset) }
    }

    companion object {
        const val DAYS_IN_WEEK = 7L
        const val MONTH_GRID_CELLS = 42L
    }
}
