package com.sortyx.crm.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sortyx.crm.data.model.Attendance
import com.sortyx.crm.viewmodel.CRMViewModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun AttendanceScreen(viewModel: CRMViewModel) {
    val todayRecord by viewModel.todayAttendance.collectAsState()
    val history by viewModel.employeeAttendance.collectAsState()

    val hasCheckedIn = todayRecord?.checkInTime != null
    val hasCheckedOut = todayRecord?.checkOutTime != null

    val gradientColors = if (hasCheckedIn && !hasCheckedOut) {
        listOf(Color(0xFF059669), Color(0xFF10B981), Color(0xFF34D399))
    } else {
        listOf(Color(0xFF2563EB), Color(0xFF3B82F6), Color(0xFF60A5FA))
    }

    val gradientBrush = Brush.sweepGradient(gradientColors)
    val gradientBrushWithAlpha = Brush.sweepGradient(gradientColors.map { it.copy(alpha = 0.08f) })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .padding(16.dp)
            .testTag("attendance_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Enterprise Attendance Gate",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = Color(0xFF0F172A),
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Large status dial
        Card(
            modifier = Modifier
                .size(240.dp)
                .clip(CircleShape),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                // Background pulse circle
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(gradientBrushWithAlpha)
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Icon(
                        imageVector = if (hasCheckedIn && !hasCheckedOut) Icons.Default.WorkHistory else Icons.Default.LockClock,
                        contentDescription = null,
                        tint = if (hasCheckedIn && !hasCheckedOut) Color(0xFF059669) else Color(0xFF2563EB),
                        modifier = Modifier.size(40.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = if (hasCheckedIn && !hasCheckedOut) "ACTIVE SHIFT" else if (hasCheckedOut) "SHIFT COMPLETED" else "SHIFT OFFLINE",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = if (hasCheckedIn && !hasCheckedOut) Color(0xFF059669) else Color(0xFF2563EB)
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    if (hasCheckedIn) {
                        val inTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(todayRecord!!.checkInTime!!))
                        Text(
                            text = "In: $inTime",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF0F172A)
                        )
                    }

                    if (hasCheckedOut) {
                        val outTime = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(todayRecord!!.checkOutTime!!))
                        Text(
                            text = "Out: $outTime",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "Worked: ${todayRecord!!.workingHours} hrs",
                            style = MaterialTheme.typography.labelMedium.copy(color = Color(0xFF059669), fontWeight = FontWeight.Bold)
                        )
                    } else if (hasCheckedIn) {
                        Text(
                            text = "Timing...",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF64748B)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Action Buttons Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(
                onClick = { viewModel.checkIn() },
                enabled = !hasCheckedIn,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2563EB),
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFF93C5FD).copy(alpha = 0.35f),
                    disabledContentColor = Color(0xFF64748B)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("check_in_button")
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Login, contentDescription = null)
                    Text("Check In", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }

            Button(
                onClick = { viewModel.checkOut() },
                enabled = hasCheckedIn && !hasCheckedOut,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF059669),
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFFA7F3D0).copy(alpha = 0.35f),
                    disabledContentColor = Color(0xFF64748B)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("check_out_button")
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Logout, contentDescription = null)
                    Text("Check Out", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        }

        HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp, modifier = Modifier.padding(vertical = 12.dp))

        // History Log Header
        Text(
            text = "Personal Shift History Log",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color(0xFF0F172A),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Start
        )

        // History list
        if (history.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No history records yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF64748B)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(history) { record ->
                    AttendanceHistoryCard(record)
                }
            }
        }
    }
}

@Composable
fun AttendanceHistoryCard(record: Attendance) {
    val displayDate = try {
        val dateObj = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(record.dateStr)
        SimpleDateFormat("EEEE, MMM dd", Locale.getDefault()).format(dateObj!!)
    } catch (e: Exception) {
        record.dateStr
    }

    val inStr = record.checkInTime?.let {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(it))
    } ?: "--:--"

    val outStr = record.checkOutTime?.let {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(it))
    } ?: "--:--"

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = displayDate,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFF0F172A)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "In: $inStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569)
                    )
                    Text(
                        text = "Out: $outStr",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF475569)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFECFDF5))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "${record.workingHours} hrs",
                    color = Color(0xFF047857),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}
