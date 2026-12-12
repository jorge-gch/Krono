package com.krono.app.core.time

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Singleton
class SystemClockProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : ClockProvider {

    private val _currentDate = MutableStateFlow(computeToday())
    override val currentDate: StateFlow<LocalDate> = _currentDate.asStateFlow()

    private val systemTimeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refresh()
        }
    }

    init {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_TICK)
        }
        runCatching {
            ContextCompat.registerReceiver(
                context,
                systemTimeReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }

    override fun now(): Instant = Instant.now()

    override fun today(): LocalDate = computeToday()

    override fun nowTime(): LocalTime = LocalTime.now(zoneId())

    override fun zoneId(): ZoneId = ZoneId.systemDefault()

    override fun refresh() {
        val updated = computeToday()
        if (_currentDate.value != updated) {
            _currentDate.value = updated
        }
    }

    private fun computeToday(): LocalDate = LocalDate.now(ZoneId.systemDefault())
}
