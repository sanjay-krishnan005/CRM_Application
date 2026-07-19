package com.sortyx.crm.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sortyx.crm.data.model.*
import com.sortyx.crm.data.repository.SortyxRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.UUID

import kotlinx.coroutines.ExperimentalCoroutinesApi

@OptIn(ExperimentalCoroutinesApi::class)
class CRMViewModel(private val repository: SortyxRepository) : ViewModel() {

    // Authentication States
    val currentUser = repository.currentUser.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError = _loginError.asStateFlow()

    private val _isAuthenticating = MutableStateFlow(false)
    val isAuthenticating = _isAuthenticating.asStateFlow()

    private val _registerError = MutableStateFlow<String?>(null)
    val registerError = _registerError.asStateFlow()

    fun clearRegisterError() {
        _registerError.value = null
    }

    // Global Core States
    val allUsers = repository.allUsers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allTasks = repository.allTasks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allReports = repository.allReports.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Logged-in Employee Specific States (Dynamically observed based on currentUser change)
    val employeeTasks: StateFlow<List<Task>> = currentUser
        .flatMapLatest { user ->
            if (user != null) {
                if (user.role == "Admin" || user.role == "Manager") {
                    repository.allTasks
                } else {
                    repository.getTasksForEmployee(user.id)
                }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val employeeReports: StateFlow<List<DailyProgressReport>> = currentUser
        .flatMapLatest { user ->
            if (user != null) {
                if (user.role == "Admin" || user.role == "Manager") {
                    repository.allReports
                } else {
                    repository.getReportsForEmployee(user.id)
                }
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val employeeAttendance: StateFlow<List<Attendance>> = currentUser
        .flatMapLatest { user ->
            if (user != null) {
                repository.getAttendanceForEmployee(user.id)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayAttendance: StateFlow<Attendance?> = currentUser
        .flatMapLatest { user ->
            if (user != null) {
                repository.getTodayAttendance(user.id)
            } else {
                flowOf(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val employeeNotifications: StateFlow<List<Notification>> = currentUser
        .flatMapLatest { user ->
            if (user != null) {
                repository.getNotificationsForEmployee(user.id)
            } else {
                flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Performance Analytics State (Derived from tasks and users)
    val productivityMetrics = combine(allUsers, allTasks) { users, tasks ->
        val totalEmployees = users.size
        val activeEmployees = users.filter { it.isActive }.size
        val openTasks = tasks.filter { it.status != "Completed" }.size
        val completedTasks = tasks.filter { it.status == "Completed" }.size
        val overdueTasks = tasks.filter { it.status == "Delayed" || (it.dueDate < System.currentTimeMillis() && it.status != "Completed") }.size

        // Calculate general productivity score
        val completedPct = if (tasks.isNotEmpty()) (completedTasks.toDouble() / tasks.size * 100) else 100.0
        val productivityScore = Math.round(completedPct * 10.0) / 10.0

        ProductivityMetrics(
            totalEmployees = totalEmployees,
            activeEmployees = activeEmployees,
            openTasks = openTasks,
            completedTasks = completedTasks,
            overdueTasks = overdueTasks,
            avgProductivityScore = productivityScore
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProductivityMetrics()
    )

    // User Operations
    fun login(email: String, password: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isAuthenticating.value = true
            _loginError.value = null
            val result = repository.login(email, password)
            _isAuthenticating.value = false
            if (result.isSuccess) {
                onSuccess()
            } else {
                _loginError.value = result.exceptionOrNull()?.message ?: "Authentication failed"
            }
        }
    }

    fun registerEmployee(
        name: String,
        email: String,
        password: String,
        role: String,
        department: String,
        managerId: String?,
        managerName: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _registerError.value = null
            val result = repository.register(name, email, password, role, department, managerId, managerName)
            if (result.isSuccess) {
                onSuccess()
            } else {
                _registerError.value = result.exceptionOrNull()?.message ?: "Registration failed. Please check network/credentials."
            }
        }
    }

    fun deleteEmployee(userId: String) {
        viewModelScope.launch {
            repository.deleteUser(userId)
        }
    }

    fun logout(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.logout()
            onSuccess()
        }
    }

    // Task Operations
    fun createTask(
        title: String,
        description: String,
        assignedEmployeeId: String,
        assignedEmployeeName: String,
        dueDate: Long,
        priority: String
    ) {
        viewModelScope.launch {
            val task = Task(
                id = UUID.randomUUID().toString(),
                title = title,
                description = description,
                assignedEmployeeId = assignedEmployeeId,
                assignedEmployeeName = assignedEmployeeName,
                dueDate = dueDate,
                priority = priority,
                status = "Pending",
                progressPercentage = 0,
                commentsCount = 0
            )
            repository.createTask(task)
        }
    }

    fun updateTaskProgress(taskId: String, progress: Int, status: String) {
        viewModelScope.launch {
            repository.updateTaskProgress(taskId, progress, status)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
        }
    }

    // Comments
    fun getCommentsForTask(taskId: String): Flow<List<TaskComment>> {
        return repository.getCommentsForTask(taskId)
    }

    fun addComment(taskId: String, commentText: String) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            val comment = TaskComment(
                id = UUID.randomUUID().toString(),
                taskId = taskId,
                authorId = user.id,
                authorName = user.name,
                commentText = commentText,
                timestamp = System.currentTimeMillis()
            )
            repository.addComment(comment)
        }
    }

    // Attendance Operations
    fun checkIn() {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            repository.checkIn(user.id)
        }
    }

    fun checkOut() {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            repository.checkOut(user.id)
        }
    }

    // Progress Reports
    fun submitDailyReport(workSummary: String, hoursWorked: Double, progressPercentage: Int, blockers: String) {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            val report = DailyProgressReport(
                id = UUID.randomUUID().toString(),
                employeeId = user.id,
                employeeName = user.name,
                date = System.currentTimeMillis(),
                workSummary = workSummary,
                hoursWorked = hoursWorked,
                progressPercentage = progressPercentage,
                blockers = blockers
            )
            repository.submitReport(report)
        }
    }

    fun markAllNotificationsAsRead() {
        val user = currentUser.value ?: return
        viewModelScope.launch {
            repository.markNotificationsAsRead(user.id)
        }
    }

    fun markNotificationAsRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationAsRead(id)
        }
    }

    fun deleteNotification(id: String) {
        viewModelScope.launch {
            repository.deleteNotification(id)
        }
    }

    fun clearAllData(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.clearAllData()
            onSuccess()
        }
    }

    fun seedDemoData(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.seedDemoData()
            onSuccess()
        }
    }
}

data class ProductivityMetrics(
    val totalEmployees: Int = 0,
    val activeEmployees: Int = 0,
    val openTasks: Int = 0,
    val completedTasks: Int = 0,
    val overdueTasks: Int = 0,
    val avgProductivityScore: Double = 0.0
)

class CRMViewModelFactory(private val repository: SortyxRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(CRMViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return CRMViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
