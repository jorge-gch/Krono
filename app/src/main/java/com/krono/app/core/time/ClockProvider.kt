package com.krono.app.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.StateFlow

interface ClockProvider {
    val currentDate: StateFlow<LocalDate>
    fun now(): Instant
    fun nowMillis(): Long = now().toEpochMilli()
    fun today(): LocalDate
    fun nowTime(): LocalTime
    fun zoneId(): ZoneId
    fun refresh()
}
