package com.krono.app.testutil

import com.krono.app.core.common.DispatcherProvider
import com.krono.app.core.time.ClockProvider
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher

class FakeClockProvider(
    initialInstant: Instant = ZonedDateTime.of(
        2026, 5, 20, 10, 0, 0, 0, ZoneId.of("America/Bogota"),
    ).toInstant(),
    private var zone: ZoneId = ZoneId.of("America/Bogota"),
) : ClockProvider {

    private var currentInstant: Instant = initialInstant
    private val _currentDate = MutableStateFlow(currentInstant.atZone(zone).toLocalDate())
    override val currentDate: StateFlow<LocalDate> = _currentDate.asStateFlow()

    override fun now(): Instant = currentInstant

    override fun today(): LocalDate = currentInstant.atZone(zone).toLocalDate()

    override fun nowTime(): LocalTime = currentInstant.atZone(zone).toLocalTime()

    override fun zoneId(): ZoneId = zone

    override fun refresh() {
        _currentDate.value = today()
    }

    fun setInstant(instant: Instant, newZone: ZoneId = zone) {
        currentInstant = instant
        zone = newZone
        _currentDate.value = today()
    }

    fun setLocalDateTime(date: LocalDate, time: LocalTime, newZone: ZoneId = zone) {
        zone = newZone
        currentInstant = ZonedDateTime.of(date, time, newZone).toInstant()
        _currentDate.value = date
    }
}

class TestDispatcherProvider(
    private val testDispatcher: TestDispatcher = StandardTestDispatcher(),
) : DispatcherProvider {
    override val io: CoroutineDispatcher = testDispatcher
    override val default: CoroutineDispatcher = testDispatcher
    override val main: CoroutineDispatcher = testDispatcher
    override val mainImmediate: CoroutineDispatcher = testDispatcher
}
