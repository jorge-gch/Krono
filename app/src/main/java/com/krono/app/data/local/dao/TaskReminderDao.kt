package com.krono.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.krono.app.data.local.entity.ReminderTaskIdPair
import com.krono.app.data.local.entity.TaskReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskReminderDao {

    @Query("SELECT * FROM task_reminders WHERE task_id = :taskId ORDER BY trigger_at_epoch_millis ASC")
    fun observeByTaskId(taskId: Long): Flow<List<TaskReminderEntity>>

    @Query("SELECT * FROM task_reminders WHERE task_id = :taskId ORDER BY trigger_at_epoch_millis ASC")
    suspend fun getByTaskId(taskId: Long): List<TaskReminderEntity>

    @Query("SELECT * FROM task_reminders WHERE id = :reminderId LIMIT 1")
    suspend fun getById(reminderId: Long): TaskReminderEntity?

    @Query("SELECT * FROM task_reminders ORDER BY id ASC")
    suspend fun getAll(): List<TaskReminderEntity>

    @Query("SELECT * FROM task_reminders WHERE status = 'SCHEDULED' ORDER BY trigger_at_epoch_millis ASC")
    suspend fun getAllScheduled(): List<TaskReminderEntity>

    @Query(
        """
        SELECT * FROM task_reminders
        WHERE status = 'SCHEDULED'
          AND trigger_at_epoch_millis <= :maxTriggerEpochMillis
        ORDER BY trigger_at_epoch_millis ASC
        LIMIT :limit
        """,
    )
    suspend fun getUpcomingScheduled(
        limit: Int,
        maxTriggerEpochMillis: Long,
    ): List<TaskReminderEntity>

    @Query(
        """
        SELECT * FROM task_reminders
        WHERE status = 'SCHEDULED'
          AND trigger_at_epoch_millis <= :nowEpochMillis
        ORDER BY trigger_at_epoch_millis ASC
        """,
    )
    suspend fun getDueOrPastScheduled(nowEpochMillis: Long): List<TaskReminderEntity>

    @Query("SELECT id FROM task_reminders WHERE task_id = :taskId AND status = 'SCHEDULED'")
    suspend fun getScheduledIdsForTask(taskId: Long): List<Long>

    @Query("SELECT id, task_id FROM task_reminders WHERE status IN ('SCHEDULED', 'FIRED')")
    suspend fun getActiveReminderTaskPairs(): List<ReminderTaskIdPair>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM task_reminders
            WHERE task_id = :taskId
              AND status = 'SCHEDULED'
              AND is_persistent = 1
        )
        """,
    )
    suspend fun hasActivePersistentReminder(taskId: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(reminder: TaskReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(reminders: List<TaskReminderEntity>): List<Long>

    @Update
    suspend fun update(reminder: TaskReminderEntity)

    @Query(
        """
        UPDATE task_reminders
        SET status = 'FIRED',
            last_fired_at_epoch_millis = :firedAtMillis,
            updated_at = :firedAtMillis
        WHERE id = :reminderId
          AND status = 'SCHEDULED'
          AND schedule_version = :expectedVersion
        """,
    )
    suspend fun markFiredIfScheduled(
        reminderId: Long,
        expectedVersion: Int,
        firedAtMillis: Long,
    ): Int

    @Query(
        """
        UPDATE task_reminders
        SET trigger_at_epoch_millis = :nextTriggerMillis,
            repeat_count = repeat_count + 1,
            schedule_version = schedule_version + 1,
            last_fired_at_epoch_millis = :firedAtMillis,
            updated_at = :firedAtMillis
        WHERE id = :reminderId
          AND status = 'SCHEDULED'
          AND schedule_version = :expectedVersion
        """,
    )
    suspend fun reschedulePersistentRepeatIfScheduled(
        reminderId: Long,
        expectedVersion: Int,
        nextTriggerMillis: Long,
        firedAtMillis: Long,
    ): Int

    @Query(
        """
        UPDATE task_reminders
        SET status = 'SCHEDULED',
            trigger_at_epoch_millis = :snoozeUntilMillis,
            is_persistent = :inheritedPersistent,
            repeat_interval_minutes = :repeatIntervalMinutes,
            max_repeats = :maxRepeats,
            repeat_count = 0,
            snooze_count = snooze_count + 1,
            schedule_version = schedule_version + 1,
            updated_at = :updatedAtMillis
        WHERE id = :reminderId
        """,
    )
    suspend fun snoozeReminder(
        reminderId: Long,
        snoozeUntilMillis: Long,
        inheritedPersistent: Boolean,
        repeatIntervalMinutes: Int,
        maxRepeats: Int,
        updatedAtMillis: Long,
    )

    @Query(
        """
        UPDATE task_reminders
        SET status = 'DISMISSED',
            schedule_version = schedule_version + 1,
            updated_at = :updatedAtMillis
        WHERE id IN (:reminderIds)
        """,
    )
    suspend fun markDismissedByIds(reminderIds: List<Long>, updatedAtMillis: Long)

    @Query(
        """
        UPDATE task_reminders
        SET status = 'CANCELLED',
            schedule_version = schedule_version + 1,
            updated_at = :updatedAtMillis
        WHERE task_id = :taskId
          AND status IN ('SCHEDULED', 'FIRED')
        """,
    )
    suspend fun markCancelledForTask(taskId: Long, updatedAtMillis: Long)

    @Query(
        """
        UPDATE task_reminders
        SET status = 'SCHEDULED',
            repeat_count = 0,
            schedule_version = schedule_version + 1,
            updated_at = :updatedAtMillis
        WHERE task_id = :taskId
          AND status = 'CANCELLED'
          AND trigger_at_epoch_millis > :nowEpochMillis
        """,
    )
    suspend fun restoreFutureCancelledForTask(
        taskId: Long,
        nowEpochMillis: Long,
        updatedAtMillis: Long,
    ): Int

    @Query(
        """
        UPDATE task_reminders
        SET trigger_at_epoch_millis = :triggerAtEpochMillis,
            schedule_version = schedule_version + 1,
            updated_at = :updatedAtMillis
        WHERE id = :reminderId
        """,
    )
    suspend fun updateTriggerTimeAndBumpVersion(
        reminderId: Long,
        triggerAtEpochMillis: Long,
        updatedAtMillis: Long,
    )

    @Query("DELETE FROM task_reminders WHERE id = :reminderId")
    suspend fun deleteById(reminderId: Long)

    @Query("DELETE FROM task_reminders WHERE task_id = :taskId")
    suspend fun deleteByTaskId(taskId: Long)

    @Query("DELETE FROM task_reminders")
    suspend fun deleteAll()
}
