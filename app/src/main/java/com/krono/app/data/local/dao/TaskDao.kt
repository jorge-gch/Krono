package com.krono.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.krono.app.data.local.entity.CalendarTaskIndicatorRow
import com.krono.app.data.local.entity.TaskEntity
import com.krono.app.data.local.entity.TaskWithDetailsRelation
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Transaction
    @Query(
        """
        SELECT t.* FROM tasks t
        LEFT JOIN categories c ON t.category_id = c.id
        ORDER BY
            CASE WHEN t.status = 'PENDING' THEN 0 ELSE 1 END ASC,
            CASE WHEN t.due_date IS NULL THEN 1 ELSE 0 END ASC,
            t.due_date ASC,
            CASE WHEN t.due_time IS NULL THEN 1 ELSE 0 END ASC,
            t.due_time ASC,
            t.priority DESC,
            t.id DESC
        """,
    )
    fun observeAllTasksWithDetails(): Flow<List<TaskWithDetailsRelation>>

    @Transaction
    @Query(
        """
        SELECT t.* FROM tasks t
        LEFT JOIN categories c ON t.category_id = c.id
        ORDER BY
            COALESCE(c.sort_order, 999) ASC,
            CASE WHEN c.name IS NULL THEN 1 ELSE 0 END ASC,
            c.name COLLATE NOCASE ASC,
            CASE WHEN t.due_date IS NULL THEN 1 ELSE 0 END ASC,
            t.due_date ASC,
            CASE WHEN t.due_time IS NULL THEN 1 ELSE 0 END ASC,
            t.due_time ASC
        """,
    )
    fun observeAllTasksSortedByCategory(): Flow<List<TaskWithDetailsRelation>>

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    fun observeTaskWithDetails(taskId: Long): Flow<TaskWithDetailsRelation?>

    @Transaction
    @Query(
        """
        SELECT * FROM tasks
        WHERE due_date = :dateIso
        ORDER BY
            CASE WHEN status = 'PENDING' THEN 0 ELSE 1 END ASC,
            CASE WHEN due_time IS NULL THEN 1 ELSE 0 END ASC,
            due_time ASC,
            priority DESC,
            id DESC
        """,
    )
    fun observeTasksForDate(dateIso: String): Flow<List<TaskWithDetailsRelation>>

    @Query(
        """
        SELECT t.due_date AS due_date,
               t.due_time AS due_time,
               t.due_at_epoch_millis AS due_at_epoch_millis,
               t.status AS status,
               t.priority AS priority,
               c.color_hex AS category_color_hex
        FROM tasks t
        LEFT JOIN categories c ON t.category_id = c.id
        WHERE t.due_date IS NOT NULL
          AND t.due_date >= :startDateIso
          AND t.due_date <= :endDateIso
        ORDER BY t.due_date ASC, t.priority DESC
        """,
    )
    fun observeCalendarTaskIndicators(
        startDateIso: String,
        endDateIso: String,
    ): Flow<List<CalendarTaskIndicatorRow>>

    @Transaction
    @Query(
        """
        SELECT * FROM tasks
        WHERE status = 'COMPLETED'
          AND completed_at IS NOT NULL
          AND completed_at >= :sinceEpochMillis
        ORDER BY completed_at DESC
        """,
    )
    fun observeCompletedTasksSince(sinceEpochMillis: Long): Flow<List<TaskWithDetailsRelation>>

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'COMPLETED'")
    fun observeCompletedCount(): Flow<Int>

    @Transaction
    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskWithDetails(taskId: Long): TaskWithDetailsRelation?

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getById(taskId: Long): TaskEntity?

    @Query("SELECT * FROM tasks ORDER BY id ASC")
    suspend fun getAll(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE status = 'PENDING' AND due_date IS NOT NULL")
    suspend fun getAllPendingWithDueDate(): List<TaskEntity>

    @Transaction
    @Query(
        """
        SELECT * FROM tasks
        WHERE status = 'PENDING'
          AND due_at_epoch_millis IS NOT NULL
          AND due_at_epoch_millis < :nowEpochMillis
          AND overdue_notified_at IS NULL
        ORDER BY due_at_epoch_millis ASC
        """,
    )
    suspend fun getOverduePendingNotNotified(nowEpochMillis: Long): List<TaskWithDetailsRelation>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Query(
        """
        UPDATE tasks
        SET status = 'COMPLETED',
            completed_at = :completedAtMillis,
            snoozed_until_epoch_millis = NULL,
            updated_at = :updatedAtMillis
        WHERE id = :taskId
        """,
    )
    suspend fun markCompleted(taskId: Long, completedAtMillis: Long, updatedAtMillis: Long)

    @Query(
        """
        UPDATE tasks
        SET status = 'PENDING',
            completed_at = NULL,
            updated_at = :updatedAtMillis
        WHERE id = :taskId
        """,
    )
    suspend fun markPending(taskId: Long, updatedAtMillis: Long)

    @Query(
        """
        UPDATE tasks
        SET overdue_notified_at = :notifiedAtMillis,
            updated_at = :updatedAtMillis
        WHERE id = :taskId
        """,
    )
    suspend fun updateOverdueNotifiedAt(
        taskId: Long,
        notifiedAtMillis: Long?,
        updatedAtMillis: Long,
    )

    @Query(
        """
        UPDATE tasks
        SET snoozed_until_epoch_millis = :snoozedUntilMillis,
            postpone_count = postpone_count + :postponeDelta,
            updated_at = :updatedAtMillis
        WHERE id = :taskId
        """,
    )
    suspend fun updateSnooze(
        taskId: Long,
        snoozedUntilMillis: Long?,
        postponeDelta: Int,
        updatedAtMillis: Long,
    )

    @Query(
        """
        UPDATE tasks
        SET due_at_epoch_millis = :dueAtEpochMillis,
            updated_at = :updatedAtMillis
        WHERE id = :taskId
        """,
    )
    suspend fun updateDueEpochMillis(
        taskId: Long,
        dueAtEpochMillis: Long?,
        updatedAtMillis: Long,
    )

    @Query("UPDATE tasks SET category_id = :targetCategoryId WHERE category_id = :sourceCategoryId")
    suspend fun reassignCategory(sourceCategoryId: Long, targetCategoryId: Long?)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteById(taskId: Long)

    @Query("DELETE FROM tasks")
    suspend fun deleteAll()
}
