package com.sortyx.crm.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable

@Entity(tableName = "users")
data class User(
    @PrimaryKey val id: String = "",
    val name: String = "",
    val email: String = "",
    val role: String = "Employee", // "Admin", "Manager", "Employee"
    val department: String = "General",
    val managerId: String? = null,
    val managerName: String? = null,
    val isActive: Boolean = true,
    val productivityScore: Double = 85.0
) : Serializable

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey val id: String = "",
    val title: String = "",
    val description: String = "",
    val assignedEmployeeId: String = "",
    val assignedEmployeeName: String = "",
    val dueDate: Long = 0L,
    val priority: String = "Medium", // "Low", "Medium", "High"
    val status: String = "Pending", // "Pending", "In Progress", "Review", "Completed", "Delayed"
    val progressPercentage: Int = 0,
    val commentsCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) : Serializable

@Entity(tableName = "task_comments")
data class TaskComment(
    @PrimaryKey val id: String = "",
    val taskId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val commentText: String = "",
    val timestamp: Long = System.currentTimeMillis()
) : Serializable

@Entity(tableName = "daily_reports")
data class DailyProgressReport(
    @PrimaryKey val id: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val date: Long = System.currentTimeMillis(),
    val workSummary: String = "",
    val hoursWorked: Double = 8.0,
    val progressPercentage: Int = 0,
    val blockers: String = ""
) : Serializable

@Entity(tableName = "attendance")
data class Attendance(
    @PrimaryKey val id: String = "", // e.g. employeeId_dateStr
    val employeeId: String = "",
    val dateStr: String = "", // "yyyy-MM-dd"
    val checkInTime: Long? = null,
    val checkOutTime: Long? = null,
    val workingHours: Double = 0.0
) : Serializable

@Entity(tableName = "notifications")
data class Notification(
    @PrimaryKey val id: String = "",
    val employeeId: String = "",
    val title: String = "",
    val message: String = "",
    val isRead: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
) : Serializable
