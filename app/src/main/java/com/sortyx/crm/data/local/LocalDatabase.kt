package com.sortyx.crm.data.local

import androidx.room.*
import com.sortyx.crm.data.model.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users")
    fun getAllUsers(): Flow<List<User>>

    @Query("SELECT * FROM users WHERE id = :id")
    fun getUserById(id: String): Flow<User?>

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserByIdSuspended(id: String): User?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User)

    @Delete
    suspend fun deleteUser(user: User)

    @Query("DELETE FROM users WHERE id = :id")
    suspend fun deleteUserById(id: String)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY dueDate ASC")
    fun getAllTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE assignedEmployeeId = :employeeId ORDER BY dueDate ASC")
    fun getTasksForEmployee(employeeId: String): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun getTaskById(id: String): Flow<Task?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: Task)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: String)
}

@Dao
interface TaskCommentDao {
    @Query("SELECT * FROM task_comments WHERE taskId = :taskId ORDER BY timestamp ASC")
    fun getCommentsForTask(taskId: String): Flow<List<TaskComment>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: TaskComment)
}

@Dao
interface DailyReportDao {
    @Query("SELECT * FROM daily_reports ORDER BY date DESC")
    fun getAllReports(): Flow<List<DailyProgressReport>>

    @Query("SELECT * FROM daily_reports WHERE employeeId = :employeeId ORDER BY date DESC")
    fun getReportsForEmployee(employeeId: String): Flow<List<DailyProgressReport>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: DailyProgressReport)
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance WHERE employeeId = :employeeId ORDER BY dateStr DESC")
    fun getAttendanceForEmployee(employeeId: String): Flow<List<Attendance>>

    @Query("SELECT * FROM attendance WHERE employeeId = :employeeId AND dateStr = :dateStr LIMIT 1")
    suspend fun getAttendanceByDay(employeeId: String, dateStr: String): Attendance?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(attendance: Attendance)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE employeeId = :employeeId ORDER BY timestamp DESC")
    fun getNotificationsForEmployee(employeeId: String): Flow<List<Notification>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: Notification)

    @Query("UPDATE notifications SET isRead = 1 WHERE employeeId = :employeeId")
    suspend fun markAllAsRead(employeeId: String)

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markAsRead(id: String)

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun deleteNotificationById(id: String)
}

@Database(
    entities = [
        User::class,
        Task::class,
        TaskComment::class,
        DailyProgressReport::class,
        Attendance::class,
        Notification::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun taskDao(): TaskDao
    abstract fun taskCommentDao(): TaskCommentDao
    abstract fun dailyReportDao(): DailyReportDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun notificationDao(): NotificationDao
}
