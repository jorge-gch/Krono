package com.krono.app.data.local

import android.app.Application
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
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
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class KronoDatabaseIntegrationTest {

    private lateinit var database: KronoDatabase
    private lateinit var categoryDao: CategoryDao
    private lateinit var taskDao: TaskDao
    private lateinit var reminderDao: TaskReminderDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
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
    fun onCreate_seedsSixDefaultCategoriesAndZeroDummyTasks() = runTest {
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

        // Re-running seed via insertOrIgnore remains idempotent
        categoryDao.insertOrIgnore(DefaultCategoriesSeed.toEntities(createdAtMillis = 2_000L))
        assertThat(categoryDao.getAll()).hasSize(6)
    }

    @Test
    fun categories_enforcesUniqueSystemKey() = runTest {
        // Trigger onCreate seed first
        assertThat(categoryDao.getAll()).hasSize(6)

        try {
            categoryDao.insert(
                CategoryEntity(
                    name = "Duplicado Personal",
                    colorHex = 0xFF000000L,
                    iconName = "person",
                    isDefault = false,
                    systemKey = Category.KEY_PERSONAL,
                    sortOrder = 99,
                    createdAt = 1_000L,
                ),
            )
            fail("Expected SQLiteConstraintException for duplicate system_key")
        } catch (expected: SQLiteConstraintException) {
            // Expected
        }
    }

    @Test
    fun deletingCategory_setsTaskCategoryIdToNullWithoutDeletingTask() = runTest {
        val customCategoryId = categoryDao.insert(
            CategoryEntity(
                name = "Proyectos",
                colorHex = 0xFFEC4899L,
                iconName = "star",
                isDefault = false,
                systemKey = null,
                sortOrder = 10,
                createdAt = 1_000L,
            ),
        )
        val taskId = taskDao.insert(
            TaskEntity(
                title = "Preparar entrega",
                categoryId = customCategoryId,
                priority = TaskPriority.HIGH,
                dueDate = "2026-05-20",
                dueTime = "10:00",
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        categoryDao.deleteById(customCategoryId)

        val reloaded = taskDao.getById(taskId)
        assertThat(reloaded).isNotNull()
        assertThat(reloaded!!.categoryId).isNull()
    }

    @Test
    fun deletingTask_cascadesDeletionToTaskReminders() = runTest {
        val taskId = taskDao.insert(
            TaskEntity(
                title = "Cita médica",
                priority = TaskPriority.URGENT,
                dueDate = "2026-06-01",
                dueTime = "09:00",
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        reminderDao.insert(
            TaskReminderEntity(
                taskId = taskId,
                kind = ReminderKind.BEFORE_DUE,
                offsetMinutes = 15,
                triggerAtEpochMillis = 10_000L,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        reminderDao.insert(
            TaskReminderEntity(
                taskId = taskId,
                kind = ReminderKind.AT_DUE,
                offsetMinutes = 0,
                triggerAtEpochMillis = 20_000L,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        assertThat(reminderDao.getByTaskId(taskId)).hasSize(2)

        taskDao.deleteById(taskId)

        assertThat(reminderDao.getByTaskId(taskId)).isEmpty()
    }

    @Test
    fun taskReminders_enforcesUniqueSlotPerTaskKindAndOffset() = runTest {
        val taskId = taskDao.insert(
            TaskEntity(
                title = "Examen",
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        reminderDao.insert(
            TaskReminderEntity(
                taskId = taskId,
                kind = ReminderKind.BEFORE_DUE,
                offsetMinutes = 30,
                triggerAtEpochMillis = 50_000L,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        try {
            reminderDao.insert(
                TaskReminderEntity(
                    taskId = taskId,
                    kind = ReminderKind.BEFORE_DUE,
                    offsetMinutes = 30,
                    triggerAtEpochMillis = 60_000L,
                    createdAt = 2_000L,
                    updatedAt = 2_000L,
                ),
            )
            fail("Expected SQLiteConstraintException for duplicate (task_id, kind, offset_minutes)")
        } catch (expected: SQLiteConstraintException) {
            // Expected
        }
    }

    @Test
    fun taskReminders_atomicCasPreventsDuplicateFiringAndSupportsPersistentRepeats() = runTest {
        val taskId = taskDao.insert(
            TaskEntity(
                title = "Pagar factura",
                isPersistentReminder = true,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        val normalId = reminderDao.insert(
            TaskReminderEntity(
                taskId = taskId,
                kind = ReminderKind.BEFORE_DUE,
                offsetMinutes = 15,
                triggerAtEpochMillis = 10_000L,
                status = ReminderStatus.SCHEDULED,
                scheduleVersion = 1,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        val persistentId = reminderDao.insert(
            TaskReminderEntity(
                taskId = taskId,
                kind = ReminderKind.AT_DUE,
                offsetMinutes = 0,
                triggerAtEpochMillis = 20_000L,
                status = ReminderStatus.SCHEDULED,
                isPersistent = true,
                repeatIntervalMinutes = 15,
                maxRepeats = 5,
                scheduleVersion = 1,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        // First CAS succeeds, second CAS with same version fails (0 rows updated)
        assertThat(reminderDao.markFiredIfScheduled(normalId, expectedVersion = 1, firedAtMillis = 10_050L))
            .isEqualTo(1)
        assertThat(reminderDao.markFiredIfScheduled(normalId, expectedVersion = 1, firedAtMillis = 10_100L))
            .isEqualTo(0)

        val firedNormal = reminderDao.getById(normalId)!!
        assertThat(firedNormal.status).isEqualTo(ReminderStatus.FIRED)
        assertThat(firedNormal.lastFiredAtEpochMillis).isEqualTo(10_050L)

        // Persistent repeat CAS bumps repeat_count and schedule_version in place
        assertThat(
            reminderDao.reschedulePersistentRepeatIfScheduled(
                reminderId = persistentId,
                expectedVersion = 1,
                nextTriggerMillis = 20_000L + 900_000L,
                firedAtMillis = 20_010L,
            ),
        ).isEqualTo(1)

        // Stale version fails
        assertThat(
            reminderDao.reschedulePersistentRepeatIfScheduled(
                reminderId = persistentId,
                expectedVersion = 1,
                nextTriggerMillis = 99_000L,
                firedAtMillis = 20_020L,
            ),
        ).isEqualTo(0)

        val repeated = reminderDao.getById(persistentId)!!
        assertThat(repeated.status).isEqualTo(ReminderStatus.SCHEDULED)
        assertThat(repeated.repeatCount).isEqualTo(1)
        assertThat(repeated.scheduleVersion).isEqualTo(2)
        assertThat(repeated.lastFiredAtEpochMillis).isEqualTo(20_010L)
    }

    @Test
    fun calendarIndicators_andTopKScheduled_andRestoreFutureCancelled_behaveCorrectly() = runTest {
        val workCat = categoryDao.getBySystemKey(Category.KEY_WORK)!!
        val taskWithCat = taskDao.insert(
            TaskEntity(
                title = "Reunión equipo",
                categoryId = workCat.id,
                priority = TaskPriority.HIGH,
                dueDate = "2026-07-10",
                dueTime = "09:00",
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        val taskWithoutCat = taskDao.insert(
            TaskEntity(
                title = "Sin categoría",
                categoryId = null,
                priority = TaskPriority.LOW,
                dueDate = "2026-07-10",
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        val indicators = taskDao.observeCalendarTaskIndicators("2026-07-01", "2026-07-31").first()
        assertThat(indicators).hasSize(2)
        assertThat(indicators[0].categoryColorHex).isEqualTo(0xFF0284C7L)
        assertThat(indicators[1].categoryColorHex).isNull()

        val pastId = reminderDao.insert(
            TaskReminderEntity(
                taskId = taskWithCat,
                kind = ReminderKind.BEFORE_DUE,
                offsetMinutes = 30,
                triggerAtEpochMillis = 5_000L,
                status = ReminderStatus.SCHEDULED,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        val midId = reminderDao.insert(
            TaskReminderEntity(
                taskId = taskWithCat,
                kind = ReminderKind.AT_DUE,
                offsetMinutes = 0,
                triggerAtEpochMillis = 15_000L,
                status = ReminderStatus.SCHEDULED,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )
        reminderDao.insert(
            TaskReminderEntity(
                taskId = taskWithoutCat,
                kind = ReminderKind.AT_DUE,
                offsetMinutes = 0,
                triggerAtEpochMillis = 25_000L,
                status = ReminderStatus.SCHEDULED,
                createdAt = 1_000L,
                updatedAt = 1_000L,
            ),
        )

        // Top-K query returns ordered subset within max horizon
        val topTwo = reminderDao.getUpcomingScheduled(limit = 2, maxTriggerEpochMillis = 30_000L)
        assertThat(topTwo.map { it.id }).containsExactly(pastId, midId).inOrder()

        // Cancel and reopen at now = 10_000L: only future (midId = 15_000L) should restore
        reminderDao.markCancelledForTask(taskWithCat, updatedAtMillis = 9_000L)
        val restoredCount = reminderDao.restoreFutureCancelledForTask(
            taskId = taskWithCat,
            nowEpochMillis = 10_000L,
            updatedAtMillis = 10_000L,
        )
        assertThat(restoredCount).isEqualTo(1)
        assertThat(reminderDao.getById(pastId)!!.status).isEqualTo(ReminderStatus.CANCELLED)
        assertThat(reminderDao.getById(midId)!!.status).isEqualTo(ReminderStatus.SCHEDULED)
        assertThat(reminderDao.getById(midId)!!.scheduleVersion).isEqualTo(3)
    }
}
