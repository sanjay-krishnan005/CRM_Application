package com.sortyx.crm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import com.sortyx.crm.data.local.AppDatabase
import com.sortyx.crm.data.repository.SortyxRepositoryImpl
import com.sortyx.crm.ui.screens.*
import com.sortyx.crm.ui.theme.MyApplicationTheme
import com.sortyx.crm.viewmodel.CRMViewModel
import com.sortyx.crm.viewmodel.CRMViewModelFactory

class MainActivity : ComponentActivity() {

    private lateinit var database: AppDatabase
    private lateinit var viewModel: CRMViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize SQLite Room Local Database
        database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "sortyx_crm_db"
        ).fallbackToDestructiveMigration().build()

        // Create Repository
        val repository = SortyxRepositoryImpl(applicationContext, database)

        // Instantiate CRM State Holder via Factory
        viewModel = ViewModelProvider(
            this,
            CRMViewModelFactory(repository)
        )[CRMViewModel::class.java]

        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                MainAppLayout(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppLayout(viewModel: CRMViewModel) {
    val currentUser by viewModel.currentUser.collectAsState()
    var currentTab by remember { mutableStateOf("Dashboard") }

    if (currentUser == null) {
        AuthScreen(
            viewModel = viewModel,
            onLoginSuccess = {
                currentTab = "Dashboard"
            }
        )
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = "Sortyx CRM",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    actions = {
                        val notifications by viewModel.employeeNotifications.collectAsState()
                        val unreadCount = notifications.count { !it.isRead }
                        var showNotificationsDialog by remember { mutableStateOf(false) }

                        IconButton(
                            onClick = { showNotificationsDialog = true },
                            modifier = Modifier.testTag("notification_bell_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge {
                                            Text(text = unreadCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = if (unreadCount > 0) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                                    contentDescription = "Notifications Inbox",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (showNotificationsDialog) {
                            NotificationsDialog(
                                viewModel = viewModel,
                                onDismiss = { showNotificationsDialog = false }
                            )
                        }

                        IconButton(
                            onClick = { viewModel.logout() },
                            modifier = Modifier.testTag("logout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                contentDescription = "Log Out",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.testTag("bottom_nav")
                ) {
                    // Tab 1: Dashboard
                    NavigationBarItem(
                        selected = currentTab == "Dashboard",
                        onClick = { currentTab = "Dashboard" },
                        icon = { Icon(Icons.Default.Dashboard, contentDescription = "Dashboard") },
                        label = { Text("Dashboard") },
                        modifier = Modifier.testTag("nav_dashboard")
                    )

                    // Tab 2: Tasks
                    NavigationBarItem(
                        selected = currentTab == "Tasks",
                        onClick = { currentTab = "Tasks" },
                        icon = { Icon(Icons.Default.Assignment, contentDescription = "Tasks") },
                        label = { Text("Tasks") },
                        modifier = Modifier.testTag("nav_tasks")
                    )

                    // Tab 3: Attendance
                    NavigationBarItem(
                        selected = currentTab == "Attendance",
                        onClick = { currentTab = "Attendance" },
                        icon = { Icon(Icons.Default.AccessTime, contentDescription = "Attendance") },
                        label = { Text("Attendance") },
                        modifier = Modifier.testTag("nav_attendance")
                    )

                    // Tab 4: Work Logs / Reports
                    NavigationBarItem(
                        selected = currentTab == "Reports",
                        onClick = { currentTab = "Reports" },
                        icon = { Icon(Icons.Default.RateReview, contentDescription = "Work Logs") },
                        label = { Text("Logs") },
                        modifier = Modifier.testTag("nav_reports")
                    )

                    // Tab 5: Corporate Directory (Employees list / details)
                    NavigationBarItem(
                        selected = currentTab == "Directory",
                        onClick = { currentTab = "Directory" },
                        icon = { Icon(Icons.Default.People, contentDescription = "Directory") },
                        label = { Text("Directory") },
                        modifier = Modifier.testTag("nav_directory")
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (currentTab) {
                    "Dashboard" -> DashboardScreen(
                        viewModel = viewModel,
                        onNavigateToTasks = { currentTab = "Tasks" },
                        onNavigateToAttendance = { currentTab = "Attendance" },
                        onNavigateToReports = { currentTab = "Reports" }
                    )
                    "Tasks" -> TaskScreen(viewModel = viewModel)
                    "Attendance" -> AttendanceScreen(viewModel = viewModel)
                    "Reports" -> DailyReportsScreen(viewModel = viewModel)
                    "Directory" -> EmployeeScreen(viewModel = viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsDialog(
    viewModel: CRMViewModel,
    onDismiss: () -> Unit
) {
    val notifications by viewModel.employeeNotifications.collectAsState()
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Inbox Alerts",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (notifications.any { !it.isRead }) {
                    TextButton(
                        onClick = { viewModel.markAllNotificationsAsRead() }
                    ) {
                        Text("Mark all read", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
            }
        },
        text = {
            if (notifications.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsNone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "All caught up!",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                    Text(
                        text = "No real-time notifications found.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            } else {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notifications) { item ->
                        val dateFormatted = java.text.SimpleDateFormat("MMM dd, HH:mm", java.util.Locale.getDefault()).format(java.util.Date(item.timestamp))
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.markNotificationAsRead(item.id) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (item.isRead) MaterialTheme.colorScheme.surface
                                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                width = 1.dp,
                                color = if (item.isRead) MaterialTheme.colorScheme.outlineVariant
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.size(36.dp)
                                        .background(
                                            color = if (item.isRead) MaterialTheme.colorScheme.surfaceVariant
                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                            shape = androidx.compose.foundation.shape.CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (item.isRead) Icons.Default.NotificationsNone else Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        tint = if (item.isRead) MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (item.isRead) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = dateFormatted,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }

                                IconButton(
                                    onClick = { viewModel.deleteNotification(item.id) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Alert",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Dismiss")
            }
        }
    )
}
