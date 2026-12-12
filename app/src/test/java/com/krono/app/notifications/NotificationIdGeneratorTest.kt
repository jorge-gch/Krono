package com.krono.app.notifications

import com.google.common.truth.Truth.assertThat
import com.krono.app.notifications.alarm.NotificationIdGenerator
import org.junit.Test

class NotificationIdGeneratorTest {

    @Test
    fun idsAreDeterministicPositiveAndStrictlyDisjointAcrossLargeRange() {
        val sampleCount = 100_000
        val seen = HashSet<Int>(sampleCount * 6 + 16)

        // Reserve fixed constants
        assertThat(seen.add(NotificationIdGenerator.SUMMARY_REMINDERS_ID)).isTrue()
        assertThat(seen.add(NotificationIdGenerator.SUMMARY_OVERDUE_ID)).isTrue()
        assertThat(seen.add(NotificationIdGenerator.OVERDUE_SUMMARY_OPEN_REQUEST_CODE)).isTrue()
        assertThat(seen.add(NotificationIdGenerator.REMINDERS_SUMMARY_OPEN_REQUEST_CODE)).isTrue()

        for (id in 1L..sampleCount.toLong()) {
            val alarm = NotificationIdGenerator.alarmRequestCode(id)
            val complete = NotificationIdGenerator.completeActionRequestCode(id)
            val snooze = NotificationIdGenerator.snoozeActionRequestCode(id)
            val open = NotificationIdGenerator.openTaskRequestCode(id)
            val dismiss = NotificationIdGenerator.dismissActionRequestCode(id)
            val notification = NotificationIdGenerator.taskNotificationId(id)

            // Determinism check
            assertThat(NotificationIdGenerator.alarmRequestCode(id)).isEqualTo(alarm)
            assertThat(NotificationIdGenerator.taskNotificationId(id)).isEqualTo(notification)

            // Strictly positive check
            assertThat(alarm).isGreaterThan(0)
            assertThat(complete).isGreaterThan(0)
            assertThat(snooze).isGreaterThan(0)
            assertThat(open).isGreaterThan(0)
            assertThat(dismiss).isGreaterThan(0)
            assertThat(notification).isGreaterThan(0)

            // Zero collisions across all namespaces and IDs
            assertThat(seen.add(alarm)).isTrue()
            assertThat(seen.add(complete)).isTrue()
            assertThat(seen.add(snooze)).isTrue()
            assertThat(seen.add(open)).isTrue()
            assertThat(seen.add(dismiss)).isTrue()
            assertThat(seen.add(notification)).isTrue()
        }
    }

    @Test
    fun sameTaskIdAlwaysMapsToSingleNotificationIdForInPlaceReplacement() {
        val first = NotificationIdGenerator.taskNotificationId(42L)
        val second = NotificationIdGenerator.taskNotificationId(42L)
        val otherTask = NotificationIdGenerator.taskNotificationId(43L)

        assertThat(first).isEqualTo(second)
        assertThat(first).isNotEqualTo(otherTask)
    }
}
