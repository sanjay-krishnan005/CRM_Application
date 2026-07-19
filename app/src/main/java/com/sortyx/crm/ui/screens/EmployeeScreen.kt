package com.sortyx.crm.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.sortyx.crm.data.model.User
import com.sortyx.crm.viewmodel.CRMViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeScreen(viewModel: CRMViewModel) {
    val currentUser by viewModel.currentUser.collectAsState()
    val employees by viewModel.allUsers.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var selectedEmployeeForDetail by remember { mutableStateOf<User?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .testTag("employee_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Corporate Directory",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF0F172A)
            )

            // Employee LazyColumn List
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(employees, key = { it.id }) { emp ->
                    EmployeeRowCard(
                        employee = emp,
                        onClick = { selectedEmployeeForDetail = emp }
                    )
                }
            }
        }

        // Add Employee FAB (Only Admins can register new staff)
        if (currentUser?.role == "Admin") {
            FloatingActionButton(
                onClick = {
                    viewModel.clearRegisterError()
                    showAddDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(24.dp)
                    .testTag("add_employee_fab"),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = "Add Employee"
                )
            }
        }
    }

    val registerError by viewModel.registerError.collectAsState()

    // Register Employee Form Dialog
    if (showAddDialog) {
        AddEmployeeDialog(
            managers = employees.filter { it.role == "Manager" || it.role == "Admin" },
            registerError = registerError,
            onDismiss = { showAddDialog = false },
            onAdd = { name, email, password, role, dept, mgrId, mgrName ->
                viewModel.registerEmployee(name, email, password, role, dept, mgrId, mgrName) {
                    showAddDialog = false
                }
            }
        )
    }

    // Detail/Hierarchy Card Dialog
    selectedEmployeeForDetail?.let { employee ->
        EmployeeDetailDialog(
            employee = employee,
            currentUser = currentUser,
            onDismiss = { selectedEmployeeForDetail = null },
            onDelete = {
                viewModel.deleteEmployee(employee.id)
                selectedEmployeeForDetail = null
            }
        )
    }
}

@Composable
fun EmployeeRowCard(
    employee: User,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("employee_row_card_${employee.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Profile Circular Initial
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(Color(0xFFEFF6FF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = employee.name.take(2).uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2563EB)
                    )
                )
            }

            // Text Info
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = employee.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF0F172A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${employee.role} • ${employee.department}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF64748B)
                )
            }

            // Productivity badge
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${employee.productivityScore}%",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF059669)
                    )
                )
                Text(
                    text = "Efficiency",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEmployeeDialog(
    managers: List<User>,
    registerError: String?,
    onDismiss: () -> Unit,
    onAdd: (name: String, email: String, password: String, role: String, department: String, managerId: String?, managerName: String?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var role by remember { mutableStateOf("Employee") }
    var dept by remember { mutableStateOf("Engineering") }
    var selectedMgrId by remember { mutableStateOf<String?>(null) }
    var selectedMgrName by remember { mutableStateOf<String?>(null) }

    val roles = listOf("Admin", "Manager", "Employee")
    val departments = listOf("Engineering", "Design", "Product", "Sales", "HR")

    var isMgrExpanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Register Team Member",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Work Email") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("employee_email_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Initial Password") },
                    trailingIcon = {
                        IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                            Icon(
                                imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle password visibility"
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth().testTag("employee_password_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                // Select Role Row
                Column {
                    Text("Corporate Role", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        roles.forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(r) }
                            )
                        }
                    }
                }

                // Select Department Row
                Column {
                    Text("Department Assignment", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        departments.take(3).forEach { d ->
                            FilterChip(
                                selected = dept == d,
                                onClick = { dept = d },
                                label = { Text(d) }
                            )
                        }
                    }
                }

                // Manager Selection
                ExposedDropdownMenuBox(
                    expanded = isMgrExpanded,
                    onExpandedChange = { isMgrExpanded = !isMgrExpanded },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        readOnly = true,
                        value = selectedMgrName ?: "Select Direct Manager",
                        onValueChange = {},
                        label = { Text("Reporting Manager") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isMgrExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    ExposedDropdownMenu(
                        expanded = isMgrExpanded,
                        onDismissRequest = { isMgrExpanded = false }
                    ) {
                        managers.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m.name) },
                                onClick = {
                                    selectedMgrId = m.id
                                    selectedMgrName = m.name
                                    isMgrExpanded = false
                                }
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = registerError != null) {
                    registerError?.let { err ->
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            if (name.isNotBlank() && email.isNotBlank() && password.length >= 6) {
                                onAdd(name, email, password, role, dept, selectedMgrId, selectedMgrName)
                            }
                        },
                        enabled = name.isNotBlank() && email.isNotBlank() && password.length >= 6,
                        modifier = Modifier.weight(1f).testTag("save_employee_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Register")
                    }
                }
            }
        }
    }
}

@Composable
fun EmployeeDetailDialog(
    employee: User,
    currentUser: User?,
    onDismiss: () -> Unit,
    onDelete: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Profile Circular Avatar Big
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = employee.name.take(2).uppercase(),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                Text(
                    text = employee.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )

                // Department & Role badge Row
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SuggestionChip(
                        onClick = {},
                        label = { Text(employee.role) }
                    )
                    SuggestionChip(
                        onClick = {},
                        label = { Text(employee.department) }
                    )
                }

                Divider()

                // Information Rows
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DetailRow(label = "Work Email", value = employee.email, icon = Icons.Default.Email)
                    DetailRow(
                        label = "Reporting Manager",
                        value = employee.managerName ?: "No reporting structure configured",
                        icon = Icons.Default.AccountTree
                    )
                    DetailRow(
                        label = "Productivity Score",
                        value = "${employee.productivityScore}% (Excellent Standing)",
                        icon = Icons.Default.TrendingUp
                    )
                }

                Divider()

                // Actions (Delete button restricted to Admins, can't delete oneself)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Close")
                    }

                    if (currentUser?.role == "Admin" && currentUser.id != employee.id) {
                        Button(
                            onClick = onDelete,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f).testTag("delete_employee_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Delete Account")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DetailRow(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
            Text(text = value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
