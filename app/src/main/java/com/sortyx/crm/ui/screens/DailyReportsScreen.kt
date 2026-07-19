package com.sortyx.crm.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.sortyx.crm.data.model.DailyProgressReport
import com.sortyx.crm.viewmodel.CRMViewModel
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

@Composable
fun DailyReportsScreen(viewModel: CRMViewModel) {
    val currentUser by viewModel.currentUser.collectAsState()
    val reports by viewModel.employeeReports.collectAsState()

    var showSubmitDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .testTag("daily_reports_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Enterprise Work Logs",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF0F172A)
            )

            // Reports Feed List
            if (reports.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Feed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No Work Logs Found",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                        Text(
                            text = "No daily work updates have been registered yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 80.dp)
                ) {
                    items(reports, key = { it.id }) { report ->
                        ReportItemCard(report = report)
                    }
                }
            }
        }

        // Submit report FAB
        FloatingActionButton(
            onClick = { showSubmitDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .testTag("submit_report_fab"),
            shape = CircleShape
        ) {
            Icon(
                imageVector = Icons.Default.RateReview,
                contentDescription = "Submit Update"
            )
        }
    }

    // Submit Daily Report Dialog
    if (showSubmitDialog) {
        SubmitReportDialog(
            onDismiss = { showSubmitDialog = false },
            onSubmit = { summary, hours, progress, blockers ->
                viewModel.submitDailyReport(summary, hours, progress, blockers)
                showSubmitDialog = false
            }
        )
    }
}

@Composable
fun ReportItemCard(report: DailyProgressReport) {
    val dateStr = SimpleDateFormat("EEEE, MMM dd, yyyy", Locale.getDefault()).format(Date(report.date))

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Row (Author & Hours)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = report.employeeName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = dateStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF64748B)
                    )
                }

                Box(
                    modifier = Modifier
                        .background(Color(0xFFEFF6FF), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${report.hoursWorked} hrs logged",
                        color = Color(0xFF2563EB),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            HorizontalDivider(color = Color(0xFFF1F5F9), thickness = 1.dp)

            // Work Summary details
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Work Summary",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF2563EB),
                        letterSpacing = 0.5.sp
                    )
                )
                Text(
                    text = report.workSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF334155)
                )
            }

            // Blockers if any
            if (report.blockers.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFEF2F2), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFFFEE2E2), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NewReleases,
                                contentDescription = "Blockers",
                                tint = Color(0xFFB91C1C),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Identified Blockers / Impediments",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFB91C1C)
                            )
                        }
                        Text(
                            text = report.blockers,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF7F1D1D)
                        )
                    }
                }
            }

            // Daily progress value
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Overall Progress",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color(0xFF64748B)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .background(Color(0xFFECFDF5), CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(report.progressPercentage.toFloat() / 100f)
                            .fillMaxHeight()
                            .background(Color(0xFF059669), CircleShape)
                    )
                }
                Text(
                    text = "${report.progressPercentage}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF0F172A)
                )
            }
        }
    }
}

@Composable
fun SubmitReportDialog(
    onDismiss: () -> Unit,
    onSubmit: (summary: String, hoursWorked: Double, progressPercentage: Int, blockers: String) -> Unit
) {
    var summary by remember { mutableStateOf("") }
    var hoursStr by remember { mutableStateOf("8.0") }
    var progress by remember { mutableStateOf(75f) }
    var blockers by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()
    var isAiPolishing by remember { mutableStateOf(false) }

    fun polishReportWithAI() {
        if (summary.isBlank()) return
        coroutineScope.launch {
            isAiPolishing = true
            try {
                val generativeModel = com.google.ai.client.generativeai.GenerativeModel(
                    modelName = "gemini-1.5-flash",
                    apiKey = com.sortyx.crm.BuildConfig.GEMINI_API_KEY
                )
                val prompt = "Rewrite and expand the following raw work summary notes into a professional and well-formatted daily work log. Use professional tone. Raw notes: '$summary'"
                val response = withContext(Dispatchers.IO) {
                    generativeModel.generateContent(prompt)
                }
                response.text?.let { text ->
                    summary = text.trim()
                }
            } catch (e: Exception) {
                summary = "Failed to polish report: ${e.message}"
            } finally {
                isAiPolishing = false
            }
        }
    }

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
                    text = "Submit Daily Progress",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Work Summary",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (summary.isNotBlank()) {
                        TextButton(
                            onClick = { polishReportWithAI() },
                            enabled = !isAiPolishing,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            if (isAiPolishing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("AI Polish", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    placeholder = { Text("What did you work on today?") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                        .testTag("report_summary_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = hoursStr,
                    onValueChange = { hoursStr = it },
                    label = { Text("Hours Worked (e.g. 8.0)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("report_hours_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = blockers,
                    onValueChange = { blockers = it },
                    label = { Text("Any Blockers / Needs Assistance? (Optional)") },
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    shape = RoundedCornerShape(12.dp)
                )

                // Day progress slider
                Column {
                    Text(
                        text = "Work Completion Progress: ${progress.toInt()}%",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Slider(
                        value = progress,
                        onValueChange = { progress = it },
                        valueRange = 0f..100f,
                        steps = 100
                    )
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
                            if (summary.isNotBlank()) {
                                val hrs = hoursStr.toDoubleOrNull() ?: 8.0
                                onSubmit(summary, hrs, progress.toInt(), blockers)
                            }
                        },
                        enabled = summary.isNotBlank(),
                        modifier = Modifier.weight(1f).testTag("save_report_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Submit")
                    }
                }
            }
        }
    }
}
