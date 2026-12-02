package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AttendanceRecord
import com.example.model.Batch
import com.example.model.DayMeta
import com.example.model.Student
import com.example.ui.AttendanceDashboardData
import com.example.ui.components.StudentQrCardDialog
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyAttendanceScreen(
    data: AttendanceDashboardData,
    onSelectMonthDelta: (Int) -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onSelectDay: (Int) -> Unit,
    onSelectBatch: (String) -> Unit,
    onOpenNewBatchDialog: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTogglePresent: (studentId: String, day: Int, markPresent: Boolean) -> Unit,
    onSetAttendanceForced: (studentId: String, day: Int, markPresent: Boolean) -> Unit,
    onToggleLock: (studentId: String, day: Int) -> Unit,
    onUnlockOnly: (studentId: String, day: Int) -> Unit,
    onMarkAllPresent: () -> Unit,
    onClearAllDay: () -> Unit,
    onAddStudentClick: () -> Unit,
    onEditStudentClick: (Student) -> Unit,
    onScanQrClick: () -> Unit = {},
    onGenerateMissingQrIdsClick: () -> Unit = {},
    showQrBadges: Boolean = true,
    modifier: Modifier = Modifier
) {
    val dayListState = rememberLazyListState()
    LaunchedEffect(data.monthInfo.monthKey, data.selectedDay) {
        val targetIdx = (data.selectedDay - 3).coerceAtLeast(0)
        dayListState.animateScrollToItem(targetIdx)
    }

    var previewQrStudent by remember { mutableStateOf<Student?>(null) }

    val filteredStudents = remember(data.students, data.searchQuery) {
        val q = data.searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            data.students
        } else {
            data.students.filter { student ->
                student.name.lowercase().contains(q) ||
                    student.qrCode.lowercase().contains(q) ||
                    student.columnValues.values.any { it.lowercase().contains(q) }
            }
        }
    }

    val totalStudents = data.students.size
    val missingQrCount = remember(data.students) { data.students.count { it.qrCode.isBlank() } }
    val presentCount = remember(data.students, data.recordsByStudentId, data.selectedDay) {
        val dayLong = data.selectedDay.toLong()
        data.students.count { stu ->
            val rec = data.recordsByStudentId[stu.id]
            (rec?.presentDays?.contains(dayLong) == true) || (rec?.lockedDays?.contains(dayLong) == true)
        }
    }
    val absentCount = (totalStudents - presentCount).coerceAtLeast(0)
    val rateFraction = if (totalStudents > 0) presentCount.toFloat() / totalStudents.toFloat() else 0f
    val animatedRate by animateFloatAsState(
        targetValue = rateFraction,
        animationSpec = spring(),
        label = "attendanceRate"
    )
    val ratePercent = (rateFraction * 100f).roundToInt().coerceIn(0, 100)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Month Auto-Detection & Batch Selector Header
            item(key = "header") {
                MonthAndBatchHeaderCard(
                    data = data,
                    onSelectMonthDelta = onSelectMonthDelta,
                    onJumpToCurrentMonth = onJumpToCurrentMonth,
                    onSelectBatch = onSelectBatch,
                    onOpenNewBatchDialog = onOpenNewBatchDialog
                )
            }

            // 2. Day Strip (1..daysInMonth)
            item(key = "day_strip") {
                LazyRow(
                    state = dayListState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(data.monthInfo.days, key = { it.day }) { dayMeta ->
                        DayPillItem(
                            dayMeta = dayMeta,
                            isSelected = dayMeta.day == data.selectedDay,
                            onClick = { onSelectDay(dayMeta.day) }
                        )
                    }
                }
            }

            // 3. Summary KPIs
            item(key = "summary_kpis") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            KpiBox(
                                label = "Present",
                                value = presentCount.toString(),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            KpiBox(
                                label = "Absent",
                                value = absentCount.toString(),
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            KpiBox(
                                label = "Rate",
                                value = "$ratePercent%",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { animatedRate },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }
            }

            // 4. Search & Bulk Tick/Untick Actions
            if (totalStudents > 0) {
                item(key = "controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = data.searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Search name, QR ID, or column...") },
                            leadingIcon = {
                                Icon(Icons.Default.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (data.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_students_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = onMarkAllPresent,
                                enabled = !data.isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("mark_all_present_button")
                            ) {
                                Icon(
                                    Icons.Default.DoneAll,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tick All Present", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onClearAllDay,
                                enabled = !data.isBusy && presentCount > 0,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("untick_all_button")
                            ) {
                                Icon(
                                    Icons.Outlined.RemoveDone,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Untick All", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Button(
                            onClick = onScanQrClick,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("daily_scan_qr_button")
                        ) {
                            Icon(
                                Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Scan Student QR Attendance", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        if (missingQrCount > 0) {
                            FilledTonalButton(
                                onClick = onGenerateMissingQrIdsClick,
                                enabled = !data.isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("generate_missing_qr_button")
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Auto-Generate Missing Student IDs ($missingQrCount)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 5. Empty State or Student Roll Call Rows
            if (totalStudents == 0) {
                item(key = "empty_students") {
                    EmptyStudentsCard(
                        batchName = data.activeBatch?.name ?: "Hello E-Attendance",
                        onAddStudentClick = onAddStudentClick
                    )
                }
            } else if (filteredStudents.isEmpty()) {
                item(key = "empty_search") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No matching students",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Try clearing the search query or add a new student.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredStudents, key = { it.id }) { student ->
                    val record = data.recordsByStudentId[student.id]
                    val dayLong = data.selectedDay.toLong()
                    val isLocked = record?.lockedDays?.contains(dayLong) == true
                    val isPresent = (record?.presentDays?.contains(dayLong) == true) || isLocked
                    val validPresentDays = (record?.presentDays.orEmpty() + record?.lockedDays.orEmpty())
                        .map { it.toInt() }
                        .filter { it in 1..data.monthInfo.daysInMonth }
                        .distinct()
                    val monthPresentCount = validPresentDays.size
                    val workingDaysCount = data.monthInfo.workingDaysCount()
                    val studentPct = data.monthInfo.calculateAttendancePercent(monthPresentCount)

                    StudentAttendanceCard(
                        student = student,
                        customColumns = data.activeBatch?.customColumns.orEmpty(),
                        isPresent = isPresent,
                        isLocked = isLocked,
                        monthPresentCount = monthPresentCount,
                        workingDaysCount = workingDaysCount,
                        monthPct = studentPct,
                        showQrBadge = showQrBadges,
                        onToggle = { nextPresent ->
                            onTogglePresent(student.id, data.selectedDay, nextPresent)
                        },
                        onSetAttendanceForced = { markPresent ->
                            onSetAttendanceForced(student.id, data.selectedDay, markPresent)
                        },
                        onToggleLock = {
                            onToggleLock(student.id, data.selectedDay)
                        },
                        onUnlockOnly = {
                            onUnlockOnly(student.id, data.selectedDay)
                        },
                        onEditClick = { onEditStudentClick(student) },
                        onQrBadgeClick = { previewQrStudent = student }
                    )
                }
            }
        }
    }

    previewQrStudent?.let { stu ->
        if (stu.qrCode.isNotBlank()) {
            StudentQrCardDialog(
                studentName = stu.name,
                groupName = data.activeBatch?.name ?: "Student QR ID",
                qrCode = stu.qrCode,
                onDismiss = { previewQrStudent = null }
            )
        }
    }
}

@Composable
private fun MonthAndBatchHeaderCard(
    data: AttendanceDashboardData,
    onSelectMonthDelta: (Int) -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onSelectBatch: (String) -> Unit,
    onOpenNewBatchDialog: () -> Unit
) {
    var batchMenuExpanded by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Batch Dropdown Pill
                Box {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { batchMenuExpanded = true }
                            .testTag("batch_selector_pill")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = data.activeBatch?.name ?: "Hello E-Attendance",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 190.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.ExpandMore,
                                contentDescription = "Switch batch",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = batchMenuExpanded,
                        onDismissRequest = { batchMenuExpanded = false }
                    ) {
                        data.batches.forEach { batch ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = batch.name,
                                        fontWeight = if (batch.id == data.activeBatch?.id) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                trailingIcon = {
                                    if (batch.id == data.activeBatch?.id) {
                                        Icon(Icons.Default.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    batchMenuExpanded = false
                                    onSelectBatch(batch.id)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("+ New Batch / Class") },
                            onClick = {
                                batchMenuExpanded = false
                                onOpenNewBatchDialog()
                            }
                        )
                    }
                }

                // Auto-Detected Month Badge / Jump to Today
                if (data.monthInfo.isCurrentMonth) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Auto Month",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                } else {
                    TextButton(
                        onClick = onJumpToCurrentMonth,
                        modifier = Modifier.testTag("jump_today_button")
                    ) {
                        Text(
                            text = "Back to Today",
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onSelectMonthDelta(-1) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("prev_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous month",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = data.monthInfo.displayTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    val selectedMeta = data.monthInfo.days.getOrNull(data.selectedDay - 1)
                    val holidayTag = if (selectedMeta?.isHoliday == true) " · Holiday" else ""
                    Text(
                        text = if (selectedMeta?.isToday == true) {
                            "Today · Day ${data.selectedDay} (${selectedMeta.dayOfWeekShort})$holidayTag"
                        } else {
                            "Day ${data.selectedDay} · ${selectedMeta?.dayOfWeekShort.orEmpty()}$holidayTag"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    )
                }

                IconButton(
                    onClick = { onSelectMonthDelta(1) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("next_month_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next month",
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun DayPillItem(
    dayMeta: DayMeta,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = when {
            isSelected -> MaterialTheme.colorScheme.primary
            dayMeta.isToday -> MaterialTheme.colorScheme.primaryContainer
            dayMeta.isHoliday -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surface
        },
        label = "dayBg"
    )
    val contentColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        dayMeta.isToday -> MaterialTheme.colorScheme.onPrimaryContainer
        dayMeta.isHoliday -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        tonalElevation = if (isSelected) 4.dp else 1.dp,
        modifier = Modifier
            .width(50.dp)
            .height(66.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("day_pill_${dayMeta.day}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = dayMeta.dayOfWeekShort,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f)
            )
            Text(
                text = dayMeta.day.toString(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(
                        if (dayMeta.isToday) {
                            if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0f)
                        }
                    )
            )
        }
    }
}

@Composable
private fun KpiBox(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.85f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun StudentAttendanceCard(
    student: Student,
    customColumns: List<String>,
    isPresent: Boolean,
    isLocked: Boolean,
    monthPresentCount: Int,
    workingDaysCount: Int,
    monthPct: Int,
    showQrBadge: Boolean = true,
    onToggle: (Boolean) -> Unit,
    onSetAttendanceForced: (Boolean) -> Unit,
    onToggleLock: () -> Unit,
    onUnlockOnly: () -> Unit,
    onEditClick: () -> Unit,
    onQrBadgeClick: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    var showLockedOptions by remember { mutableStateOf(false) }
    val toggleBg by animateColorAsState(
        targetValue = when {
            isPresent -> MaterialTheme.colorScheme.secondaryContainer
            isLocked -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        },
        label = "toggleBg"
    )
    val toggleBorder by animateColorAsState(
        targetValue = when {
            isLocked -> MaterialTheme.colorScheme.tertiary
            isPresent -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.outline
        },
        label = "toggleBorder"
    )

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEditClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar initials
            val initials = remember(student.name) {
                student.name.trim()
                    .split(Regex("\\s+"))
                    .take(2)
                    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                    .joinToString("")
                    .ifEmpty { "?" }
            }
            val avatarColor = when (student.name.hashCode().absoluteValue % 3) {
                0 -> MaterialTheme.colorScheme.primaryContainer
                1 -> MaterialTheme.colorScheme.tertiaryContainer
                else -> MaterialTheme.colorScheme.secondaryContainer
            }
            val avatarTextColor = when (student.name.hashCode().absoluteValue % 3) {
                0 -> MaterialTheme.colorScheme.onPrimaryContainer
                1 -> MaterialTheme.colorScheme.onTertiaryContainer
                else -> MaterialTheme.colorScheme.onSecondaryContainer
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(avatarColor)
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = avatarTextColor
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit student",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(14.dp)
                    )
                }

                val filledColumns = customColumns.mapNotNull { col ->
                    val v = student.columnValues[col]?.trim()
                    if (!v.isNullOrEmpty()) col to v else null
                }

                if ((showQrBadge && student.qrCode.isNotBlank()) || filledColumns.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (showQrBadge && student.qrCode.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onQrBadgeClick)
                                    .testTag("student_qr_badge_${student.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCode2,
                                        contentDescription = "Show QR code",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "ID: ${student.qrCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        filledColumns.forEach { (col, v) ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Text(
                                    text = "$col: $v",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "$monthPresentCount / $workingDaysCount days · $monthPct%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Tactile Tick = Present / Untick = Absent button (long press to lock/unlock)
            Box {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = toggleBg,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(1.5.dp, toggleBorder, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .combinedClickable(
                            onClick = {
                                if (isLocked) {
                                    showLockedOptions = true
                                } else {
                                    onToggle(!isPresent)
                                }
                            },
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                showLockedOptions = false
                                onToggleLock()
                            }
                        )
                        .testTag("attendance_toggle_${student.id}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (isPresent) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                            contentDescription = when {
                                isLocked && isPresent -> "Present, locked. Tap for tick options or long press to unlock"
                                isLocked && !isPresent -> "Absent, locked. Tap for tick options or long press to unlock"
                                isPresent -> "Present, tap to mark absent or hold to lock"
                                else -> "Absent, tap to mark present or hold to lock"
                            },
                            tint = if (isPresent) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPresent) stringResource(R.string.present_label) else stringResource(R.string.absent_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isPresent) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        if (isLocked) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Locked",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                if (isLocked) {
                    DropdownMenu(
                        expanded = showLockedOptions,
                        onDismissRequest = { showLockedOptions = false }
                    ) {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            },
                            text = {
                                Text(
                                    text = "Tick Present (Locked)",
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            onClick = {
                                showLockedOptions = false
                                onSetAttendanceForced(true)
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            text = {
                                Text(text = "Untick & Unlock (Absent)")
                            },
                            onClick = {
                                showLockedOptions = false
                                onSetAttendanceForced(false)
                            }
                        )
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    Icons.Default.LockOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            },
                            text = { Text("Unlock Only") },
                            onClick = {
                                showLockedOptions = false
                                onUnlockOnly()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStudentsCard(
    batchName: String,
    onAddStudentClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_attendance_hero),
                contentDescription = "Add students to begin attendance",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Start your register for $batchName",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Add student names and optional columns (like Phone, Course, or Shift), then tick for Present or untick for Absent.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAddStudentClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_add_student_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Add First Student")
            }
        }
    }
}
