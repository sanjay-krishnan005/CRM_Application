package com.sortyx.crm.data.repository

import android.content.Context
import com.sortyx.crm.data.local.*
import com.sortyx.crm.data.model.*
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

interface SortyxRepository {
    val currentUser: Flow<User?>
    val allUsers: Flow<List<User>>
    val allTasks: Flow<List<Task>>
    val allReports: Flow<List<DailyProgressReport>>

    fun getUserById(id: String): Flow<User?>
    fun getTasksForEmployee(employeeId: String): Flow<List<Task>>
    fun getTaskById(id: String): Flow<Task?>
    fun getCommentsForTask(taskId: String): Flow<List<TaskComment>>
    fun getReportsForEmployee(employeeId: String): Flow<List<DailyProgressReport>>
    fun getAttendanceForEmployee(employeeId: String): Flow<List<Attendance>>
    fun getTodayAttendance(employeeId: String): Flow<Attendance?>

    suspend fun login(email: String, password: String): Result<User>
    suspend fun register(
        name: String,
        email: String,
        password: String,
        role: String,
        department: String,
        managerId: String?,
        managerName: String?
    ): Result<User>
    suspend fun logout(): Result<Unit>

    suspend fun insertUser(user: User): Result<Unit>
    suspend fun deleteUser(userId: String): Result<Unit>

    suspend fun createTask(task: Task): Result<Unit>
    suspend fun updateTaskProgress(taskId: String, progress: Int, status: String): Result<Unit>
    suspend fun deleteTask(taskId: String): Result<Unit>

    suspend fun addComment(comment: TaskComment): Result<Unit>
    suspend fun submitReport(report: DailyProgressReport): Result<Unit>

    suspend fun checkIn(employeeId: String): Result<Attendance>
    suspend fun checkOut(employeeId: String): Result<Attendance>

    fun getNotificationsForEmployee(employeeId: String): Flow<List<Notification>>
    suspend fun insertNotification(notification: Notification): Result<Unit>
    suspend fun markNotificationsAsRead(employeeId: String): Result<Unit>
    suspend fun markNotificationAsRead(id: String): Result<Unit>
    suspend fun deleteNotification(id: String): Result<Unit>

    suspend fun clearAllData(): Result<Unit>
    suspend fun seedDemoData(): Result<Unit>
}

class SortyxRepositoryImpl(
    private val context: Context,
    private val db: AppDatabase,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) : SortyxRepository {

    private val userDao = db.userDao()
    private val taskDao = db.taskDao()
    private val commentDao = db.taskCommentDao()
    private val reportDao = db.dailyReportDao()
    private val attendanceDao = db.attendanceDao()
    private val notificationDao = db.notificationDao()

    private val _currentUserState = MutableStateFlow<User?>(null)
    override val currentUser: Flow<User?> = _currentUserState.asStateFlow()

    private val listenerRegistrations = mutableListOf<com.google.firebase.firestore.ListenerRegistration>()

    private val isFirebaseReady: Boolean
        get() = try {
            FirebaseApp.getInstance()
            FirebaseAuth.getInstance() != null && FirebaseFirestore.getInstance() != null
        } catch (e: Exception) {
            false
        }

    init {
        scope.launch {
            val prefs = context.getSharedPreferences("sortyx_prefs", Context.MODE_PRIVATE)
            val hasInitialized = prefs.getBoolean("has_initialized", false)
            if (!hasInitialized) {
                // Do not seed default data on first launch to ensure a real, pristine workspace freshly.
                // Seed data is only loaded on explicit request from the login screen.
                prefs.edit().putBoolean("has_initialized", true).apply()
            }
            restoreSession()
            startFirestoreSync()
        }
    }

    private suspend fun seedDefaultData() {
        val defaultUsers = listOf(
            User("admin_1", "Sarah Connor", "admin@sortyx.com", "Admin", "Management", null, null, true, 95.0),
            User("manager_1", "Marcus Wright", "manager@sortyx.com", "Manager", "Engineering", "admin_1", "Sarah Connor", true, 88.0),
            User("employee_1", "John Doe", "employee@sortyx.com", "Employee", "Engineering", "manager_1", "Marcus Wright", true, 82.0),
            User("employee_2", "Jane Smith", "jane@sortyx.com", "Employee", "Design", "manager_1", "Marcus Wright", true, 91.0)
        )
        for (u in defaultUsers) {
            if (userDao.getUserByIdSuspended(u.id) == null) {
                userDao.insertUser(u)
            }
            if (isFirebaseReady) {
                try {
                    FirebaseFirestore.getInstance().collection("users").document(u.id).set(u).await()
                } catch (e: Exception) {
                    // Fail silently
                }
            }
        }

        val sampleTasks = listOf(
            Task("task_1", "Implement Core CRM Database", "Design and integrate local and remote repository modules.", "employee_1", "John Doe", System.currentTimeMillis() + 86400000 * 2, "High", "In Progress", 40, 1),
            Task("task_2", "Refine Theme & Visual Accents", "Apply Sortyx blue/green theme guidelines with Material 3.", "employee_2", "Jane Smith", System.currentTimeMillis() + 86400000 * 4, "Medium", "Pending", 0, 0),
            Task("task_3", "Conduct Code Review", "Review database schema optimizations.", "manager_1", "Marcus Wright", System.currentTimeMillis() - 86400000, "High", "Completed", 100, 2),
            Task("task_4", "Release v1.0 Production APK", "Verify signed bundle configuration.", "employee_1", "John Doe", System.currentTimeMillis() - 86400000 * 2, "High", "Delayed", 75, 0)
        )
        for (t in sampleTasks) {
            taskDao.insertTask(t)
            if (isFirebaseReady) {
                try {
                    FirebaseFirestore.getInstance().collection("tasks").document(t.id).set(t).await()
                } catch (e: Exception) {
                    // Fail silently
                }
            }
        }
    }

    private suspend fun restoreSession() {
        if (isFirebaseReady) {
            try {
                val fbUser = FirebaseAuth.getInstance().currentUser
                if (fbUser != null) {
                    val doc = FirebaseFirestore.getInstance().collection("users").document(fbUser.uid).get().await()
                    val user = doc.toObject(User::class.java)
                    if (user != null) {
                        _currentUserState.value = user
                        userDao.insertUser(user)
                        val prefs = context.getSharedPreferences("sortyx_prefs", Context.MODE_PRIVATE)
                        prefs.edit().putString("logged_in_user_id", user.id).apply()
                        return
                    }
                }
            } catch (e: Exception) {
                // Fail silently
            }
        }
        if (_currentUserState.value == null) {
            val prefs = context.getSharedPreferences("sortyx_prefs", Context.MODE_PRIVATE)
            val loggedInUserId = prefs.getString("logged_in_user_id", null)
            if (loggedInUserId != null) {
                val user = userDao.getUserByIdSuspended(loggedInUserId)
                if (user != null) {
                    _currentUserState.value = user
                } else {
                    prefs.edit().remove("logged_in_user_id").apply()
                }
            }
        }
    }

    override suspend fun clearAllData(): Result<Unit> {
        stopFirestoreSync()
        return try {
            db.clearAllTables()
            val prefs = context.getSharedPreferences("sortyx_prefs", Context.MODE_PRIVATE)
            prefs.edit()
                .putBoolean("has_initialized", true)
                .remove("logged_in_user_id")
                .apply()
            _currentUserState.value = null
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun seedDemoData(): Result<Unit> {
        return try {
            seedDefaultData()
            val defaultEmp = userDao.getUserByIdSuspended("employee_1")
            if (defaultEmp != null) {
                _currentUserState.value = defaultEmp
                val prefs = context.getSharedPreferences("sortyx_prefs", Context.MODE_PRIVATE)
                prefs.edit().putString("logged_in_user_id", "employee_1").apply()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override val allUsers: Flow<List<User>> = userDao.getAllUsers()
    override val allTasks: Flow<List<Task>> = taskDao.getAllTasks()
    override val allReports: Flow<List<DailyProgressReport>> = reportDao.getAllReports()

    override fun getUserById(id: String): Flow<User?> = userDao.getUserById(id)

    override fun getTasksForEmployee(employeeId: String): Flow<List<Task>> =
        taskDao.getTasksForEmployee(employeeId)

    override fun getTaskById(id: String): Flow<Task?> = taskDao.getTaskById(id)

    override fun getCommentsForTask(taskId: String): Flow<List<TaskComment>> =
        commentDao.getCommentsForTask(taskId)

    override fun getReportsForEmployee(employeeId: String): Flow<List<DailyProgressReport>> =
        reportDao.getReportsForEmployee(employeeId)

    override fun getAttendanceForEmployee(employeeId: String): Flow<List<Attendance>> =
        attendanceDao.getAttendanceForEmployee(employeeId)

    override fun getTodayAttendance(employeeId: String): Flow<Attendance?> {
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        return flow {
            emit(attendanceDao.getAttendanceByDay(employeeId, todayStr))
        }
    }

    override suspend fun login(email: String, password: String): Result<User> {
        if (isFirebaseReady) {
            try {
                val authResult = FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password).await()
                val uid = authResult.user?.uid ?: throw Exception("Auth failed")
                val doc = FirebaseFirestore.getInstance().collection("users").document(uid).get().await()
                val user = doc.toObject(User::class.java) ?: throw Exception("User data missing in Firestore")
                userDao.insertUser(user)
                _currentUserState.value = user
                val prefs = context.getSharedPreferences("sortyx_prefs", Context.MODE_PRIVATE)
                prefs.edit().putString("logged_in_user_id", user.id).apply()
                startFirestoreSync()
                return Result.success(user)
            } catch (e: Exception) {
                // If firebase failed, attempt local fallback check for seamless offline support
            }
        }

        // Local Fallback Authentication
        val allLocalUsers = userDao.getAllUsers().first()
        val match = allLocalUsers.find { it.email.trim().equals(email.trim(), ignoreCase = true) }
        return if (match != null) {
            _currentUserState.value = match
            val prefs = context.getSharedPreferences("sortyx_prefs", Context.MODE_PRIVATE)
            prefs.edit().putString("logged_in_user_id", match.id).apply()
            startFirestoreSync()
            Result.success(match)
        } else {
            Result.failure(Exception("Invalid email or password. Please use admin@sortyx.com, manager@sortyx.com or employee@sortyx.com to login instantly."))
        }
    }

    override suspend fun register(
        name: String,
        email: String,
        password: String,
        role: String,
        department: String,
        managerId: String?,
        managerName: String?
    ): Result<User> {
        val newId = if (isFirebaseReady) {
            try {
                val defaultAuth = FirebaseAuth.getInstance()
                if (defaultAuth.currentUser != null) {
                    // Admin is registering an employee: use a temporary secondary FirebaseApp instance
                    // to prevent signing out the Admin on the current device.
                    val options = FirebaseApp.getInstance().options
                    val tempAppName = "TempRegister_${System.currentTimeMillis()}"
                    val tempApp = FirebaseApp.initializeApp(context, options, tempAppName)
                    try {
                        val tempAuth = FirebaseAuth.getInstance(tempApp)
                        val authResult = tempAuth.createUserWithEmailAndPassword(email, password).await()
                        authResult.user?.uid ?: UUID.randomUUID().toString()
                    } finally {
                        tempApp.delete()
                    }
                } else {
                    // Normal registration (first admin setup)
                    val authResult = defaultAuth.createUserWithEmailAndPassword(email, password).await()
                    authResult.user?.uid ?: UUID.randomUUID().toString()
                }
            } catch (e: Exception) {
                UUID.randomUUID().toString()
            }
        } else {
            UUID.randomUUID().toString()
        }

        val newUser = User(
            id = newId,
            name = name,
            email = email,
            role = role,
            department = department,
            managerId = managerId,
            managerName = managerName,
            isActive = true,
            productivityScore = 80.0
        )

        // Save locally
        userDao.insertUser(newUser)

        // Only log in as this user on the current device if there is no user currently logged in
        if (_currentUserState.value == null) {
            _currentUserState.value = newUser
            val prefs = context.getSharedPreferences("sortyx_prefs", Context.MODE_PRIVATE)
            prefs.edit().putString("logged_in_user_id", newUser.id).apply()
        }

        // Save to Firebase Firestore if ready
        if (isFirebaseReady) {
            try {
                FirebaseFirestore.getInstance().collection("users").document(newId).set(newUser).await()
            } catch (e: Exception) {
                // Fail silently
            }
        }

        startFirestoreSync()
        return Result.success(newUser)
    }

    override suspend fun logout(): Result<Unit> {
        stopFirestoreSync()
        if (isFirebaseReady) {
            try {
                FirebaseAuth.getInstance().signOut()
            } catch (e: Exception) {
                // Ignore
            }
        }
        val prefs = context.getSharedPreferences("sortyx_prefs", Context.MODE_PRIVATE)
        prefs.edit().remove("logged_in_user_id").apply()
        _currentUserState.value = null
        return Result.success(Unit)
    }

    override suspend fun insertUser(user: User): Result<Unit> {
        userDao.insertUser(user)
        if (isFirebaseReady) {
            try {
                FirebaseFirestore.getInstance().collection("users").document(user.id).set(user).await()
            } catch (e: Exception) {
                // Fail silently
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteUser(userId: String): Result<Unit> {
        userDao.deleteUserById(userId)
        if (isFirebaseReady) {
            try {
                FirebaseFirestore.getInstance().collection("users").document(userId).delete().await()
            } catch (e: Exception) {
                // Fail silently
            }
        }
        return Result.success(Unit)
    }

    override suspend fun createTask(task: Task): Result<Unit> {
        taskDao.insertTask(task)
        
        // Generate a real-time Notification for the assigned employee
        val notification = Notification(
            id = UUID.randomUUID().toString(),
            employeeId = task.assignedEmployeeId,
            title = "New Task Assigned: ${task.title}",
            message = "You have been assigned a new task: ${task.description}. Priority: ${task.priority}.",
            isRead = false,
            timestamp = System.currentTimeMillis()
        )
        try {
            notificationDao.insertNotification(notification)
            if (isFirebaseReady) {
                FirebaseFirestore.getInstance().collection("notifications").document(notification.id).set(notification).await()
            }
        } catch (e: Exception) {
            // Fail silently or log
        }

        if (isFirebaseReady) {
            try {
                FirebaseFirestore.getInstance().collection("tasks").document(task.id).set(task).await()
            } catch (e: Exception) {
                // Fail silently
            }
        }
        return Result.success(Unit)
    }

    override suspend fun updateTaskProgress(taskId: String, progress: Int, status: String): Result<Unit> {
        val currentTask = taskDao.getTaskById(taskId).first() ?: return Result.failure(Exception("Task not found"))
        val updatedTask = currentTask.copy(progressPercentage = progress, status = status)
        taskDao.insertTask(updatedTask)

        if (isFirebaseReady) {
            try {
                FirebaseFirestore.getInstance().collection("tasks").document(taskId)
                    .update("progressPercentage", progress, "status", status).await()
            } catch (e: Exception) {
                // Fail silently
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteTask(taskId: String): Result<Unit> {
        taskDao.deleteTaskById(taskId)
        if (isFirebaseReady) {
            try {
                FirebaseFirestore.getInstance().collection("tasks").document(taskId).delete().await()
            } catch (e: Exception) {
                // Fail silently
            }
        }
        return Result.success(Unit)
    }

    override suspend fun addComment(comment: TaskComment): Result<Unit> {
        commentDao.insertComment(comment)
        if (isFirebaseReady) {
            try {
                FirebaseFirestore.getInstance().collection("task_comments").document(comment.id).set(comment).await()
            } catch (e: Exception) {
                // Fail silently
            }
        }

        // Increment commentsCount in parent task
        val task = taskDao.getTaskById(comment.taskId).first()
        if (task != null) {
            val updated = task.copy(commentsCount = task.commentsCount + 1)
            taskDao.insertTask(updated)
            if (isFirebaseReady) {
                try {
                    FirebaseFirestore.getInstance().collection("tasks").document(task.id)
                        .update("commentsCount", updated.commentsCount).await()
                } catch (e: Exception) {
                    // Fail silently
                }
            }
        }

        return Result.success(Unit)
    }

    override suspend fun submitReport(report: DailyProgressReport): Result<Unit> {
        reportDao.insertReport(report)
        if (isFirebaseReady) {
            try {
                FirebaseFirestore.getInstance().collection("daily_reports").document(report.id).set(report).await()
            } catch (e: Exception) {
                // Fail silently
            }
        }
        return Result.success(Unit)
    }

    override suspend fun checkIn(employeeId: String): Result<Attendance> {
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val recordId = "${employeeId}_$todayStr"
        val existing = attendanceDao.getAttendanceByDay(employeeId, todayStr)

        val attendance = if (existing != null) {
            existing.copy(checkInTime = System.currentTimeMillis())
        } else {
            Attendance(
                id = recordId,
                employeeId = employeeId,
                dateStr = todayStr,
                checkInTime = System.currentTimeMillis(),
                checkOutTime = null,
                workingHours = 0.0
            )
        }

        attendanceDao.insertAttendance(attendance)
        if (isFirebaseReady) {
            try {
                FirebaseFirestore.getInstance().collection("attendance").document(recordId).set(attendance).await()
            } catch (e: Exception) {
                // Fail silently
            }
        }
        return Result.success(attendance)
    }

    override suspend fun checkOut(employeeId: String): Result<Attendance> {
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val recordId = "${employeeId}_$todayStr"
        val existing = attendanceDao.getAttendanceByDay(employeeId, todayStr) ?: return Result.failure(Exception("Must check in first"))

        val checkOutTime = System.currentTimeMillis()
        val checkInTime = existing.checkInTime ?: checkOutTime
        val diffMs = checkOutTime - checkInTime
        val diffHours = diffMs.toDouble() / (1000 * 60 * 60)
        val workingHours = Math.round(diffHours * 100.0) / 100.0 // 2 decimal places

        val attendance = existing.copy(
            checkOutTime = checkOutTime,
            workingHours = workingHours
        )

        attendanceDao.insertAttendance(attendance)
        if (isFirebaseReady) {
            try {
                FirebaseFirestore.getInstance().collection("attendance").document(recordId).set(attendance).await()
            } catch (e: Exception) {
                // Fail silently
            }
        }
        return Result.success(attendance)
    }

    override fun getNotificationsForEmployee(employeeId: String): Flow<List<Notification>> {
        return notificationDao.getNotificationsForEmployee(employeeId)
    }

    override suspend fun insertNotification(notification: Notification): Result<Unit> {
        return try {
            notificationDao.insertNotification(notification)
            if (isFirebaseReady) {
                try {
                    FirebaseFirestore.getInstance().collection("notifications").document(notification.id).set(notification).await()
                } catch (e: Exception) {
                    // Fail silently
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun markNotificationsAsRead(employeeId: String): Result<Unit> {
        return try {
            notificationDao.markAllAsRead(employeeId)
            if (isFirebaseReady) {
                try {
                    val querySnapshot = FirebaseFirestore.getInstance().collection("notifications")
                        .whereEqualTo("employeeId", employeeId)
                        .get().await()
                    val batch = FirebaseFirestore.getInstance().batch()
                    for (doc in querySnapshot.documents) {
                        batch.update(doc.reference, "isRead", true)
                    }
                    batch.commit().await()
                } catch (e: Exception) {
                    // Fail silently
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun markNotificationAsRead(id: String): Result<Unit> {
        return try {
            notificationDao.markAsRead(id)
            if (isFirebaseReady) {
                try {
                    FirebaseFirestore.getInstance().collection("notifications").document(id)
                        .update("isRead", true).await()
                } catch (e: Exception) {
                    // Fail silently
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteNotification(id: String): Result<Unit> {
        return try {
            notificationDao.deleteNotificationById(id)
            if (isFirebaseReady) {
                try {
                    FirebaseFirestore.getInstance().collection("notifications").document(id).delete().await()
                } catch (e: Exception) {
                    // Fail silently
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun stopFirestoreSync() {
        synchronized(listenerRegistrations) {
            for (reg in listenerRegistrations) {
                try {
                    reg.remove()
                } catch (e: Exception) {
                    // Ignore
                }
            }
            listenerRegistrations.clear()
        }
    }

    private fun startFirestoreSync() {
        if (!isFirebaseReady) return
        
        stopFirestoreSync()

        val firestore = FirebaseFirestore.getInstance()

        synchronized(listenerRegistrations) {
            try {
                val userReg = firestore.collection("users")
                    .addSnapshotListener { snapshots, error ->
                        if (error != null) return@addSnapshotListener
                        if (snapshots != null) {
                            scope.launch {
                                for (change in snapshots.documentChanges) {
                                    try {
                                        val user = change.document.toObject(User::class.java)
                                        when (change.type) {
                                            com.google.firebase.firestore.DocumentChange.Type.ADDED,
                                            com.google.firebase.firestore.DocumentChange.Type.MODIFIED -> {
                                                userDao.insertUser(user)
                                            }
                                            com.google.firebase.firestore.DocumentChange.Type.REMOVED -> {
                                                userDao.deleteUserById(user.id)
                                            }
                                        }
                                    } catch (e: Exception) {
                                        // Ignore parse errors
                                    }
                                }
                            }
                        }
                    }
                listenerRegistrations.add(userReg)
            } catch (e: Exception) {
                // Ignore
            }

            try {
                val taskReg = firestore.collection("tasks")
                    .addSnapshotListener { snapshots, error ->
                        if (error != null) return@addSnapshotListener
                        if (snapshots != null) {
                            scope.launch {
                                for (change in snapshots.documentChanges) {
                                    try {
                                        val task = change.document.toObject(Task::class.java)
                                        when (change.type) {
                                            com.google.firebase.firestore.DocumentChange.Type.ADDED,
                                            com.google.firebase.firestore.DocumentChange.Type.MODIFIED -> {
                                                taskDao.insertTask(task)
                                            }
                                            com.google.firebase.firestore.DocumentChange.Type.REMOVED -> {
                                                taskDao.deleteTaskById(task.id)
                                            }
                                        }
                                    } catch (e: Exception) {
                                        // Ignore
                                    }
                                }
                            }
                        }
                    }
                listenerRegistrations.add(taskReg)
            } catch (e: Exception) {
                // Ignore
            }

            try {
                val commentReg = firestore.collection("task_comments")
                    .addSnapshotListener { snapshots, error ->
                        if (error != null) return@addSnapshotListener
                        if (snapshots != null) {
                            scope.launch {
                                for (change in snapshots.documentChanges) {
                                    try {
                                        val comment = change.document.toObject(TaskComment::class.java)
                                        when (change.type) {
                                            com.google.firebase.firestore.DocumentChange.Type.ADDED,
                                            com.google.firebase.firestore.DocumentChange.Type.MODIFIED -> {
                                                commentDao.insertComment(comment)
                                            }
                                            com.google.firebase.firestore.DocumentChange.Type.REMOVED -> {
                                                // Ignore
                                            }
                                        }
                                    } catch (e: Exception) {
                                        // Ignore
                                    }
                                }
                            }
                        }
                    }
                listenerRegistrations.add(commentReg)
            } catch (e: Exception) {
                // Ignore
            }

            try {
                val reportReg = firestore.collection("daily_reports")
                    .addSnapshotListener { snapshots, error ->
                        if (error != null) return@addSnapshotListener
                        if (snapshots != null) {
                            scope.launch {
                                for (change in snapshots.documentChanges) {
                                    try {
                                        val report = change.document.toObject(DailyProgressReport::class.java)
                                        when (change.type) {
                                            com.google.firebase.firestore.DocumentChange.Type.ADDED,
                                            com.google.firebase.firestore.DocumentChange.Type.MODIFIED -> {
                                                reportDao.insertReport(report)
                                            }
                                            com.google.firebase.firestore.DocumentChange.Type.REMOVED -> {
                                                // Ignore
                                            }
                                        }
                                    } catch (e: Exception) {
                                        // Ignore
                                    }
                                }
                            }
                        }
                    }
                listenerRegistrations.add(reportReg)
            } catch (e: Exception) {
                // Ignore
            }

            try {
                val attReg = firestore.collection("attendance")
                    .addSnapshotListener { snapshots, error ->
                        if (error != null) return@addSnapshotListener
                        if (snapshots != null) {
                            scope.launch {
                                for (change in snapshots.documentChanges) {
                                    try {
                                        val attendance = change.document.toObject(Attendance::class.java)
                                        when (change.type) {
                                            com.google.firebase.firestore.DocumentChange.Type.ADDED,
                                            com.google.firebase.firestore.DocumentChange.Type.MODIFIED -> {
                                                attendanceDao.insertAttendance(attendance)
                                            }
                                            com.google.firebase.firestore.DocumentChange.Type.REMOVED -> {
                                                // Ignore
                                            }
                                        }
                                    } catch (e: Exception) {
                                        // Ignore
                                    }
                                }
                            }
                        }
                    }
                listenerRegistrations.add(attReg)
            } catch (e: Exception) {
                // Ignore
            }

            try {
                val notReg = firestore.collection("notifications")
                    .addSnapshotListener { snapshots, error ->
                        if (error != null) return@addSnapshotListener
                        if (snapshots != null) {
                            scope.launch {
                                for (change in snapshots.documentChanges) {
                                    try {
                                        val notification = change.document.toObject(Notification::class.java)
                                        when (change.type) {
                                            com.google.firebase.firestore.DocumentChange.Type.ADDED,
                                            com.google.firebase.firestore.DocumentChange.Type.MODIFIED -> {
                                                notificationDao.insertNotification(notification)
                                            }
                                            com.google.firebase.firestore.DocumentChange.Type.REMOVED -> {
                                                notificationDao.deleteNotificationById(notification.id)
                                            }
                                        }
                                    } catch (e: Exception) {
                                        // Ignore
                                    }
                                }
                            }
                        }
                    }
                listenerRegistrations.add(notReg)
            } catch (e: Exception) {
                // Ignore
            }
        }
    }
}
