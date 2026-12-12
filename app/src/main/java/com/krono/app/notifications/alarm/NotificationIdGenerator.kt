package com.krono.app.notifications.alarm

/**
 * Deterministic positive bit-partitioned ID generator for PendingIntents and Notifications.
 *
 * Uses the lower 28 bits (up to 268,435,455 distinct entity IDs) combined with strictly
 * disjoint high-nibble namespaces (`0x1..0x6`), guaranteeing zero collisions across all
 * action types, alarms, notifications, and fixed summary constants.
 */
object NotificationIdGenerator {

    private const val PAYLOAD_MASK_LONG = 0x0FFFFFFFL
    private const val PAYLOAD_MASK_INT = 0x0FFFFFFF

    private const val NS_ALARM = 0x10000000
    private const val NS_COMPLETE_ACTION = 0x20000000
    private const val NS_SNOOZE_ACTION = 0x30000000
    private const val NS_OPEN_TASK = 0x40000000
    private const val NS_DISMISS_ACTION = 0x50000000
    private const val NS_TASK_NOTIFICATION = 0x60000000

    const val SUMMARY_REMINDERS_ID = 1001
    const val SUMMARY_OVERDUE_ID = 1002
    const val OVERDUE_SUMMARY_OPEN_REQUEST_CODE = 0x70000001
    const val REMINDERS_SUMMARY_OPEN_REQUEST_CODE = 0x70000002

    fun alarmRequestCode(reminderId: Long): Int =
        encode(reminderId, NS_ALARM)

    fun completeActionRequestCode(taskId: Long): Int =
        encode(taskId, NS_COMPLETE_ACTION)

    fun snoozeActionRequestCode(reminderId: Long): Int =
        encode(reminderId, NS_SNOOZE_ACTION)

    fun openTaskRequestCode(taskId: Long): Int =
        encode(taskId, NS_OPEN_TASK)

    fun dismissActionRequestCode(reminderId: Long): Int =
        encode(reminderId, NS_DISMISS_ACTION)

    fun taskNotificationId(taskId: Long): Int =
        encode(taskId, NS_TASK_NOTIFICATION)

    private fun encode(entityId: Long, namespace: Int): Int {
        val safePayload = (entityId.coerceAtLeast(0L) and PAYLOAD_MASK_LONG).toInt() and PAYLOAD_MASK_INT
        return safePayload or namespace
    }
}
