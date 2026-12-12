package com.krono.app

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.krono.app.data.local.dao.CategoryDao
import com.krono.app.data.local.dao.TaskDao
import com.krono.app.data.local.dao.TaskReminderDao
import com.krono.app.data.local.database.DefaultCategoriesSeed
import com.krono.app.data.local.database.KronoDatabase
import com.krono.app.data.local.database.KronoDatabaseCallback
import com.krono.app.data.local.entity.CategoryEntity
import com.krono.app.data.local.entity.TaskEntity
import com.krono.app.data.local.entity.TaskReminderEntity
import com.krono.app.domain.model.Category
import com.krono.app.domain.model.ReminderKind
import com.krono.app.domain.model.ReminderStatus
import com.krono.app.domain.model.TaskPriority
import com.krono.app.domain.model.TaskStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class KronoDatabaseInstrumentedTest {

    private lateinit var database: KronoDatabase
    private lateinit var categoryDao: CategoryDao
    private lateinit var taskDao: TaskDao
    private lateinit var reminderDao: TaskReminderDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, KronoDatabase::class.java)
            .addCallback(KronoDatabaseCallback())
            .allowMainThreadQueries()
            .build()
        categoryDao = database.categoryDao()
        taskDao = database.taskDao()
        reminderDao = database.taskReminderDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun onCreate_seedsSixDefaultCategoriesAndZeroDummyTasks() = runBlocking {
        val categories = categoryDao.getAll()
        val tasks = taskDao.getAll()

        assertThat(categories).hasSize(6)
        assertThat(categories.map { it.systemKey }).containsExactly(
            Category.KEY_PERSONAL,
            Category.KEY_UNIVERSITY,
            Category.KEY_WORK,
            Category.KEY_HEALTH,
            Category.KEY_SHOPPING,
            Category.KEY_OTHER,
        ).inOrder()
        assertThat(categories.map { it.colorHex }).containsExactly(
            0xFF6366F1L,
            0xFF8B5CF6L,
            0xFF0284C7L,
            0xFF10B981L,
            0xFFF59E0BL,
            0xFF64748BL,
        ).inOrder()
        assertThat(categories.all { it.isDefault }).isTrue()
        assertThat(tasks).isEmpty()

        // Idempotent re-seed keeps exactly 6 default categories
        categoryDao.insertOrIgnore(DefaultCategoriesSeed.toEntities(createdAtMillis = 5_000L))
        assertThat(categoryDao.getAll()).hasSize(6)
    }

    @Test
    fun foreignKeysAndUniqueConstraints_areEnforcedOnDeviceSqlite() = runBlocking {
        // Trigger onCreate seed
        assertThat(categoryDao.getAll()).hasSize(6)

        // UNIQUE(system_key) on categories
        try {
            categoryDao.insert(
                CategoryEntity(
                    name = "Duplicada",
                    colorHex = 0xFF111111L,
                    iconName = "person",
                    isDefault = false,
                    systemKey = Category.KEY_WORK,
                    sortOrder = 99,
                    createdAt = 1_000L,
                ),
            )
            fail("Expected SQLiteConstraintException for duplicate system_key")
        } catch (_: SQLiteConstraintException) {
            // Expected
        }

        // ON DELETE SET NULL from categories -> tasks
        val customCatId = categoryDao.insert(
            CategoryEntity(
                name = "Finanzas",
                colorHex = 0xFF06B6D4L,
                iconName = "star",
                isDefault = false,
                systemKey = null,
                sortOrder = 10,
                createdAt = 1_000L,
            ),
        )
        val taskId = taskDao.insert(
            TaskEntity(
                title = "Declarar impuestos",
                categoryId = customCatId,
                priority = TaskPriority.HIGH,
                dueDate = "2026-08-15",
                dueTime = "10:00",
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        categoryDao.deleteById(customCatId)
        val reloadedTask = taskDao.getById(taskId)
        assertThat(reloadedTask).isNotNull()
        assertThat(reloadedTask!!.categoryId).isNull()

        // UNIQUE(task_id, kind, offset_minutes) on task_reminders
        reminderDao.insert(
            TaskReminderEntity(
                taskId = taskId,
                kind = ReminderKind.BEFORE_DUE,
                offsetMinutes = 15,
                triggerAtEpochMillis = 20_000L,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        try {
            reminderDao.insert(
                TaskReminderEntity(
                    taskId = taskId,
                    kind = ReminderKind.BEFORE_DUE,
                    offsetMinutes = 15,
                    triggerAtEpochMillis = 30_000L,
                    createdAt = 2_000L,
                    updatedAt = 2_000L,
                ),
            )
            fail("Expected SQLiteConstraintException for duplicate reminder slot")
        } catch (_: SQLiteConstraintException) {
            // Expected
        }

        // ON DELETE CASCADE from tasks -> task_reminders
        taskDao.deleteById(taskId)
        assertThat(reminderDao.getByTaskId(taskId)).isEmpty()
    }

    @Test
    fun crudRelationsAndCalendarIndicators_workEndToEnd() = runBlocking {
        val universityCat = categoryDao.getBySystemKey(Category.KEY_UNIVERSITY)!!
        val taskId = taskDao.insert(
            TaskEntity(
                title = "Entrega proyecto",
                description = "Subir repositorio",
                categoryId = universityCat.id,
                priority = TaskPriority.URGENT,
                dueDate = "2026-09-01",
                dueTime = "18:00",
                isPersistentReminder = true,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        reminderDao.insert(
            TaskReminderEntity(
                taskId = taskId,
                kind = ReminderKind.AT_DUE,
                offsetMinutes = 0,
                triggerAtEpochMillis = 50_000L,
                isPersistent = true,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        val details = taskDao.getTaskWithDetails(taskId)
        assertThat(details).isNotNull()
        assertThat(details!!.category?.systemKey).isEqualTo(Category.KEY_UNIVERSITY)
        assertThat(details.reminders).hasSize(1)

        val indicators = taskDao.observeCalendarTaskIndicators("2026-09-01", "2026-09-30").first()
        assertThat(indicators).hasSize(1)
        assertThat(indicators.first().categoryColorHex).isEqualTo(0xFF8B5CF6L)

        val counts = categoryDao.observeWithTaskCount().first()
        val uniCount = counts.first { it.category.id == universityCat.id }
        assertThat(uniCount.totalTaskCount).isEqualTo(1)
        assertThat(uniCount.pendingTaskCount).isEqualTo(1)
        assertThat(uniCount.completedTaskCount).isEqualTo(0)

        taskDao.markCompleted(taskId, completedAtMillis = 60_000L, updatedAtMillis = 60_000L)
        assertThat(taskDao.getById(taskId)!!.status).isEqualTo(TaskStatus.COMPLETED)
    }

    @Test
    fun atomicCasWindowTopKAndReopenFutureOnly_workDeterministically() = runBlocking {
        val taskId = taskDao.insert(
            TaskEntity(
                title = "Control médico",
                isPersistentReminder = true,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        val beforeId = reminderDao.insert(
            TaskReminderEntity(
                taskId = taskId,
                kind = ReminderKind.BEFORE_DUE,
                offsetMinutes = 30,
                triggerAtEpochMillis = 10_000L,
                status = ReminderStatus.SCHEDULED,
                scheduleVersion = 1,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        val atDueId = reminderDao.insert(
            TaskReminderEntity(
                taskId = taskId,
                kind = ReminderKind.AT_DUE,
                offsetMinutes = 0,
                triggerAtEpochMillis = 40_000L,
                status = ReminderStatus.SCHEDULED,
                isPersistent = true,
                repeatIntervalMinutes = 15,
                maxRepeats = 5,
                scheduleVersion = 1,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        // Top-K returns earliest scheduled within horizon
        val topOne = reminderDao.getUpcomingScheduled(limit = 1, maxTriggerEpochMillis = 100_000L)
        assertThat(topOne.map { it.id }).containsExactly(beforeId)

        // Atomic CAS for normal reminder fires once and rejects second attempt
        assertThat(reminderDao.markFiredIfScheduled(beforeId, expectedVersion = 1, firedAtMillis = 10_010L))
            .isEqualTo(1)
        assertThat(reminderDao.markFiredIfScheduled(beforeId, expectedVersion = 1, firedAtMillis = 10_020L))
            .isEqualTo(0)

        // Atomic CAS for persistent repeat increments repeat_count and schedule_version
        assertThat(
            reminderDao.reschedulePersistentRepeatIfScheduled(
                reminderId = atDueId,
                expectedVersion = 1,
                nextTriggerMillis = 130_000L,
                firedAtMillis = 40_010L,
            ),
        ).isEqualTo(1)
        assertThat(
            reminderDao.reschedulePersistentRepeatIfScheduled(
                reminderId = atDueId,
                expectedVersion = 1,
                nextTriggerMillis = 200_000L,
                firedAtMillis = 40_020L,
            ),
        ).isEqualTo(0)

        // Cancel all and restore only triggers strictly after now (50_000L)
        reminderDao.markCancelledForTask(taskId, updatedAtMillis = 45_000L)
        val restored = reminderDao.restoreFutureCancelledForTask(
            taskId = taskId,
            nowEpochMillis = 50_000L,
            updatedAtMillis = 50_000L,
        )
        assertThat(restored).isEqualTo(1)
        assertThat(reminderDao.getById(beforeId)!!.status).isEqualTo(ReminderStatus.CANCELLED)
        assertThat(reminderDao.getById(atDueId)!!.status).isEqualTo(ReminderStatus.SCHEDULED)
        assertThat(reminderDao.getById(atDueId)!!.scheduleVersion).isEqualTo(4)
    }
}
