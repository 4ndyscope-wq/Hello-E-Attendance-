package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Student
import com.example.ui.AttendanceDashboardData
import com.example.ui.theme.HelloEpsWhiteSheetTheme
import kotlinx.coroutines.launch

private val NAME_COL_WIDTH = 148.dp
private val EXTRA_COL_WIDTH = 90.dp
private val DATE_COL_WIDTH = 46.dp
private val SUMMARY_COL_WIDTH = 52.dp
private val HEADER_SLANT_HEIGHT = 72.dp
private val SLANT_OFFSET_X = 32.dp
private val ROW_HEIGHT = 52.dp

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MonthlySheetScreen(
    data: AttendanceDashboardData,
    onSelectMonthDelta: (Int) -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onTogglePresent: (studentId: String, day: Int, markPresent: Boolean) -> Unit,
    onSetAttendanceForced: (studentId: String, day: Int, markPresent: Boolean) -> Unit,
    onToggleLock: (studentId: String, day: Int) -> Unit,
    onUnlockOnly: (studentId: String, day: Int) -> Unit,
    onMarkAllForDay: (day: Int, markPresent: Boolean) -> Unit,
    onEditStudentClick: (Student) -> Unit,
    onAddStudentClick: () -> Unit,
    onAddColumnClick: () -> Unit,
    onRenameColumnClick: (String) -> Unit,
    onRemoveColumnClick: (String) -> Unit,
    onShareCsvClick: () -> Unit,
    onDownloadPdfClick: () -> Unit = {},
    onScanQrClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hScrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    val customColumns = data.activeBatch?.customColumns.orEmpty()
    val monthInfo = data.monthInfo
    val workingDaysCount = monthInfo.workingDaysCount()

    var activeColumnMenu by remember { mutableStateOf<String?>(null) }
    var activeDayMenu by remember { mutableStateOf<Int?>(null) }
    var activeLockedCell by remember { mutableStateOf<Pair<String, Int>?>(null) }

    // Ensure at least 12 numbered rows like a classic attendance control sheet
    val fillerRowCount = (12 - data.students.size).coerceAtLeast(1)

    HelloEpsWhiteSheetTheme {
        val controlStroke = MaterialTheme.colorScheme.onSurface

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            // Compact Top Controls Bar
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.75.dp, controlStroke),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onSelectMonthDelta(-1) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous month"
                            )
                        }
                        Column {
                            Text(
                                text = monthInfo.displayTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (monthInfo.isCurrentMonth) {
                                    "Auto Month · Today: Day ${monthInfo.todayDayOfMonth}"
                                } else {
                                    "${data.students.size} students"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { onSelectMonthDelta(1) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next month"
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            if (!monthInfo.isCurrentMonth) {
                                onJumpToCurrentMonth()
                            }
                            val targetDay = monthInfo.todayDayOfMonth
                            val offsetPx = with(density) {
                                ((targetDay - 2).coerceAtLeast(0) * DATE_COL_WIDTH.toPx()).toInt()
                            }
                            scope.launch {
                                hScrollState.animateScrollTo(offsetPx.coerceAtLeast(0))
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            Icons.Default.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Today", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onAddStudentClick,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("sheet_add_student_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add Student",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FilledTonalButton(
                        onClick = onAddColumnClick,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("sheet_add_column_button")
                    ) {
                        Icon(Icons.Default.ViewColumn, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add Column",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = onScanQrClick,
                        enabled = data.activeBatch != null,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("sheet_scan_qr_button")
                    ) {
                        Icon(
                            Icons.Default.QrCodeScanner,
                            contentDescription = "Scan student QR code",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Scan QR",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FilledTonalButton(
                        onClick = onDownloadPdfClick,
                        enabled = data.activeBatch != null,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("download_pdf_button")
                    ) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = "Download attendance sheet as PDF",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "PDF",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FilledTonalButton(
                        onClick = onShareCsvClick,
                        enabled = data.students.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .testTag("share_csv_button")
                    ) {
                        Icon(
                            Icons.Default.IosShare,
                            contentDescription = stringResource(R.string.share_report),
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "CSV",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Crisp White Paper Register Sheet with Dark Visible Stroke Lines & Vibrant Color Coding
        val gridLineColor = MaterialTheme.colorScheme.onSurface
        val strongBorderColor = MaterialTheme.colorScheme.onSurface
        val todayHighlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
        val todayHeaderFill = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        val holidayStripeColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        val holidayHeaderFill = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
        val evenHeaderFill = MaterialTheme.colorScheme.surface
        val oddHeaderFill = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        val presentCellTint = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        val lockedCellTint = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.90f)
        val zebraRowColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.52f)

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(2.dp, strongBorderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Colorful Gradient Top Ribbon
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary,
                                        MaterialTheme.colorScheme.tertiary
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        // Sheet Title Banner & Colored Metadata Badges
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.Start),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary,
                                border = BorderStroke(1.5.dp, strongBorderColor)
                            ) {
                                Text(
                                    text = "ATTENDANCE CONTROL",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.1.sp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                border = BorderStroke(1.25.dp, strongBorderColor)
                            ) {
                                Text(
                                    text = "Hold: Tick+Lock / Untick+Unlock",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.25.dp, strongBorderColor)
                            ) {
                                Text(
                                    text = "GROUP: ${data.activeBatch?.name?.uppercase() ?: "HELLO E-ATTENDANCE"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                border = BorderStroke(1.25.dp, strongBorderColor)
                            ) {
                                Text(
                                    text = "${monthInfo.displayTitle.uppercase()} · $workingDaysCount DAYS",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (monthInfo.saturdayHolidayEnabled) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                },
                                border = BorderStroke(1.25.dp, strongBorderColor)
                            ) {
                                Text(
                                    text = if (monthInfo.saturdayHolidayEnabled) "SAT = HOLIDAY" else "SAT = WORKING",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (monthInfo.saturdayHolidayEnabled) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    },
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Table Header Row: Vibrant Left STUDENT NAME Box + Colorized Slanted Date Headers
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(NAME_COL_WIDTH)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(topStart = 8.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                                    .drawGridCellBorders(
                                        borderColor = strongBorderColor,
                                        strokeDp = 2.dp,
                                        drawTop = true,
                                        drawBottom = true,
                                        drawLeft = true,
                                        drawRight = true
                                    )
                                    .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "STUDENT NAME",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(hScrollState),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                monthInfo.days.forEachIndexed { idx, dayMeta ->
                                    val slantFill = when {
                                        dayMeta.isToday -> todayHeaderFill
                                        dayMeta.isHoliday -> holidayHeaderFill
                                        idx % 2 == 1 -> oddHeaderFill
                                        else -> evenHeaderFill
                                    }
                                    SlantedDateHeaderCell(
                                        label = "${dayMeta.day} ${dayMeta.dayOfWeekShort.take(3)}",
                                        isToday = dayMeta.isToday,
                                        isHoliday = dayMeta.isHoliday,
                                        isLastSlantedCell = false,
                                        lineColor = gridLineColor,
                                        fillColor = slantFill,
                                        topHighlightColor = when {
                                            dayMeta.isToday -> MaterialTheme.colorScheme.primary
                                            dayMeta.isHoliday -> MaterialTheme.colorScheme.error
                                            else -> Color.Transparent
                                        },
                                        textColor = when {
                                            dayMeta.isToday -> MaterialTheme.colorScheme.primary
                                            dayMeta.isHoliday -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        onClick = {
                                            if (data.students.isNotEmpty()) {
                                                activeDayMenu = dayMeta.day
                                            }
                                        },
                                        modifier = Modifier.testTag("sheet_day_header_${dayMeta.day}")
                                    ) {
                                        DropdownMenu(
                                            expanded = activeDayMenu == dayMeta.day,
                                            onDismissRequest = { activeDayMenu = null }
                                        ) {
                                            DropdownMenuItem(
                                                leadingIcon = { Icon(Icons.Default.DoneAll, contentDescription = null) },
                                                text = { Text("Tick All Present (Day ${dayMeta.day})") },
                                                onClick = {
                                                    activeDayMenu = null
                                                    onMarkAllForDay(dayMeta.day, true)
                                                }
                                            )
                                            DropdownMenuItem(
                                                leadingIcon = { Icon(Icons.Outlined.RemoveDone, contentDescription = null) },
                                                text = { Text("Untick All (Day ${dayMeta.day})") },
                                                onClick = {
                                                    activeDayMenu = null
                                                    onMarkAllForDay(dayMeta.day, false)
                                                }
                                            )
                                        }
                                    }
                                }

                                // Slanted Summary Columns ("TOTAL" and "%")
                                SlantedDateHeaderCell(
                                    label = "TOTAL",
                                    isToday = false,
                                    isHoliday = false,
                                    isLastSlantedCell = false,
                                    width = SUMMARY_COL_WIDTH,
                                    lineColor = gridLineColor,
                                    fillColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                                    topHighlightColor = MaterialTheme.colorScheme.secondary,
                                    textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    onClick = {}
                                ) {}
                                SlantedDateHeaderCell(
                                    label = "%",
                                    isToday = false,
                                    isHoliday = false,
                                    isLastSlantedCell = true,
                                    width = SUMMARY_COL_WIDTH,
                                    lineColor = gridLineColor,
                                    fillColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                    topHighlightColor = MaterialTheme.colorScheme.primary,
                                    textColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    onClick = {}
                                ) {}

                                if (customColumns.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(SLANT_OFFSET_X))
                                    customColumns.forEach { col ->
                                        Box(
                                            modifier = Modifier
                                                .width(EXTRA_COL_WIDTH)
                                                .height(42.dp)
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.90f))
                                                .drawGridCellBorders(
                                                    borderColor = strongBorderColor,
                                                    strokeDp = 2.dp,
                                                    drawTop = true,
                                                    drawBottom = true,
                                                    drawLeft = true,
                                                    drawRight = true
                                                )
                                                .clickable { activeColumnMenu = col }
                                                .padding(horizontal = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = col.uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            DropdownMenu(
                                                expanded = activeColumnMenu == col,
                                                onDismissRequest = { activeColumnMenu = null }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Rename \"$col\"") },
                                                    onClick = {
                                                        activeColumnMenu = null
                                                        onRenameColumnClick(col)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Remove \"$col\"") },
                                                    onClick = {
                                                        activeColumnMenu = null
                                                        onRemoveColumnClick(col)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Spacer(modifier = Modifier.width(SLANT_OFFSET_X + 4.dp))
                                }
                            }
                        }

                        // Grid Body: Crisp White Zebra-Striped Rows + Classic Numbered Empty Rows
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            itemsIndexed(data.students, key = { _, s -> s.id }) { index, student ->
                                val record = data.recordsByStudentId[student.id]
                                val presentDays = record?.presentDays
                                    ?.map { it.toInt() }
                                    ?.filter { it in 1..monthInfo.daysInMonth }
                                    ?.toSet()
                                    ?: emptySet()
                                val lockedDays = record?.lockedDays
                                    ?.map { it.toInt() }
                                    ?.filter { it in 1..monthInfo.daysInMonth }
                                    ?.toSet()
                                    ?: emptySet()
                                val effectivePresentDays = presentDays + lockedDays
                                val isOddRow = index % 2 == 1
                                val rowBaseBg = if (isOddRow) zebraRowColor else MaterialTheme.colorScheme.surface

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Leftside Student Name Grid Cell with Colored Index Pill
                                    Box(
                                        modifier = Modifier
                                            .width(NAME_COL_WIDTH)
                                            .height(ROW_HEIGHT)
                                            .background(rowBaseBg)
                                            .drawGridCellBorders(
                                                borderColor = gridLineColor,
                                                strokeDp = 1.75.dp,
                                                drawTop = false,
                                                drawBottom = true,
                                                drawLeft = true,
                                                drawRight = true
                                            )
                                            .clickable { onEditStudentClick(student) }
                                            .padding(horizontal = 6.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                            ) {
                                                Text(
                                                    text = "${index + 1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = student.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = if (student.qrCode.isBlank()) 2 else 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (student.qrCode.isNotBlank()) {
                                                    Text(
                                                        text = "ID: ${student.qrCode}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Scrollable Cells: Date Tick/Untick Grid -> Total -> % -> Custom Columns
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(hScrollState),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        monthInfo.days.forEach { dayMeta ->
                                            val isLocked = dayMeta.day in lockedDays
                                            val isPresent = dayMeta.day in effectivePresentDays
                                            val cellBg = when {
                                                isLocked -> lockedCellTint
                                                isPresent -> presentCellTint
                                                dayMeta.isHoliday -> holidayStripeColor
                                                dayMeta.isToday -> todayHighlightColor
                                                else -> rowBaseBg
                                            }
                                            val isLockedMenuOpen = activeLockedCell == (student.id to dayMeta.day)
                                            Box(
                                                modifier = Modifier
                                                    .width(DATE_COL_WIDTH)
                                                    .height(ROW_HEIGHT)
                                                    .background(cellBg)
                                                    .drawGridCellBorders(
                                                        borderColor = gridLineColor,
                                                        strokeDp = 1.7.dp,
                                                        drawTop = false,
                                                        drawBottom = true,
                                                        drawLeft = false,
                                                        drawRight = true
                                                    )
                                                    .combinedClickable(
                                                        onClick = {
                                                            if (isLocked) {
                                                                activeLockedCell = student.id to dayMeta.day
                                                            } else {
                                                                onTogglePresent(student.id, dayMeta.day, !isPresent)
                                                            }
                                                        },
                                                        onLongClick = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            activeLockedCell = null
                                                            onToggleLock(student.id, dayMeta.day)
                                                        }
                                                    )
                                                    .testTag("sheet_cell_${student.id}_${dayMeta.day}")
                                            ) {
                                                if (isPresent) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .size(26.dp)
                                                            .align(Alignment.Center)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isLocked) {
                                                                    MaterialTheme.colorScheme.secondary
                                                                } else {
                                                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                                                                }
                                                            )
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Check,
                                                            contentDescription = if (isLocked) "Present, locked" else "Present",
                                                            tint = if (isLocked) {
                                                                MaterialTheme.colorScheme.onSecondary
                                                            } else {
                                                                MaterialTheme.colorScheme.secondary
                                                            },
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                } else if (dayMeta.isHoliday) {
                                                    Text(
                                                        text = "HOL",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 9.sp,
                                                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.70f),
                                                        modifier = Modifier.align(Alignment.Center)
                                                    )
                                                }
                                                if (isLocked) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier
                                                            .align(Alignment.TopEnd)
                                                            .padding(top = 2.dp, end = 2.dp)
                                                            .size(14.dp)
                                                            .clip(CircleShape)
                                                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Lock,
                                                            contentDescription = "Locked Present, tap for options or long press to untick and unlock",
                                                            tint = MaterialTheme.colorScheme.tertiary,
                                                            modifier = Modifier.size(9.dp)
                                                        )
                                                    }
                                                    DropdownMenu(
                                                        expanded = isLockedMenuOpen,
                                                        onDismissRequest = { activeLockedCell = null }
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
                                                                activeLockedCell = null
                                                                onSetAttendanceForced(student.id, dayMeta.day, true)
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
                                                                activeLockedCell = null
                                                                onSetAttendanceForced(student.id, dayMeta.day, false)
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
                                                                activeLockedCell = null
                                                                onUnlockOnly(student.id, dayMeta.day)
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // Total Present Count
                                        Box(
                                            modifier = Modifier
                                                .width(SUMMARY_COL_WIDTH)
                                                .height(ROW_HEIGHT)
                                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f))
                                                .drawGridCellBorders(
                                                    borderColor = gridLineColor,
                                                    strokeDp = 1.75.dp,
                                                    drawTop = false,
                                                    drawBottom = true,
                                                    drawLeft = false,
                                                    drawRight = true
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = effectivePresentDays.size.toString(),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }

                                        // Color-coded Attendance Percentage Badge
                                        val pct = monthInfo.calculateAttendancePercent(effectivePresentDays.size)
                                        val pctBg = when {
                                            pct >= 75 -> MaterialTheme.colorScheme.secondaryContainer
                                            pct >= 50 -> MaterialTheme.colorScheme.tertiaryContainer
                                            else -> MaterialTheme.colorScheme.errorContainer
                                        }
                                        val pctFg = when {
                                            pct >= 75 -> MaterialTheme.colorScheme.onSecondaryContainer
                                            pct >= 50 -> MaterialTheme.colorScheme.onTertiaryContainer
                                            else -> MaterialTheme.colorScheme.onErrorContainer
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(SUMMARY_COL_WIDTH)
                                                .height(ROW_HEIGHT)
                                                .background(rowBaseBg)
                                                .drawGridCellBorders(
                                                    borderColor = gridLineColor,
                                                    strokeDp = 1.75.dp,
                                                    drawTop = false,
                                                    drawBottom = true,
                                                    drawLeft = false,
                                                    drawRight = true
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = pctBg
                                            ) {
                                                Text(
                                                    text = "$pct%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = pctFg,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }

                                        if (customColumns.isNotEmpty()) {
                                            Spacer(modifier = Modifier.width(SLANT_OFFSET_X))
                                            customColumns.forEach { col ->
                                                Box(
                                                    modifier = Modifier
                                                        .width(EXTRA_COL_WIDTH)
                                                        .height(ROW_HEIGHT)
                                                        .background(rowBaseBg)
                                                        .drawGridCellBorders(
                                                            borderColor = gridLineColor,
                                                            strokeDp = 1.75.dp,
                                                            drawTop = false,
                                                            drawBottom = true,
                                                            drawLeft = true,
                                                            drawRight = true
                                                        )
                                                        .clickable { onEditStudentClick(student) }
                                                        .padding(horizontal = 6.dp),
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    Text(
                                                        text = student.columnValues[col].orEmpty(),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.width(SLANT_OFFSET_X + 4.dp))
                                        }
                                    }
                                }
                            }

                            // Crisp white numbered blank rows with vertical Today & Sunday coloring
                            items(fillerRowCount, key = { idx -> "blank_row_$idx" }) { blankIdx ->
                                val rowNumber = data.students.size + blankIdx + 1
                                val isFirstBlank = blankIdx == 0
                                val isOddBlank = (data.students.size + blankIdx) % 2 == 1
                                val blankBg = if (isOddBlank) zebraRowColor else MaterialTheme.colorScheme.surface
                                val totalDaysWidth = DATE_COL_WIDTH * monthInfo.days.size
                                val totalGridWidth = totalDaysWidth + (SUMMARY_COL_WIDTH * 2) +
                                    if (customColumns.isNotEmpty()) {
                                        SLANT_OFFSET_X + (EXTRA_COL_WIDTH * customColumns.size)
                                    } else {
                                        SLANT_OFFSET_X + 4.dp
                                    }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(NAME_COL_WIDTH)
                                            .height(ROW_HEIGHT)
                                            .background(blankBg)
                                            .drawGridCellBorders(
                                                borderColor = gridLineColor,
                                                strokeDp = 1.75.dp,
                                                drawTop = false,
                                                drawBottom = true,
                                                drawLeft = true,
                                                drawRight = true
                                            )
                                            .clickable(onClick = onAddStudentClick)
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Text(
                                            text = if (isFirstBlank) "$rowNumber. + Add student..." else "$rowNumber.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isFirstBlank) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(hScrollState)
                                    ) {
                                        Spacer(
                                            modifier = Modifier
                                                .width(totalGridWidth)
                                                .height(ROW_HEIGHT)
                                                .background(blankBg)
                                                .drawBehind {
                                                    val stroke = 1.7.dp.toPx()
                                                    val half = stroke / 2f
                                                    val dayW = DATE_COL_WIDTH.toPx()
                                                    val sumW = SUMMARY_COL_WIDTH.toPx()
                                                    val extraW = EXTRA_COL_WIDTH.toPx()
                                                    val slantGap = SLANT_OFFSET_X.toPx()
                                                    val h = size.height

                                                    var x = 0f
                                                    monthInfo.days.forEach { dayMeta ->
                                                        if (dayMeta.isHoliday) {
                                                            drawRect(
                                                                color = holidayStripeColor,
                                                                topLeft = Offset(x, 0f),
                                                                size = androidx.compose.ui.geometry.Size(dayW, h)
                                                            )
                                                        } else if (dayMeta.isToday) {
                                                            drawRect(
                                                                color = todayHighlightColor,
                                                                topLeft = Offset(x, 0f),
                                                                size = androidx.compose.ui.geometry.Size(dayW, h)
                                                            )
                                                        }
                                                        x += dayW
                                                        drawLine(gridLineColor, Offset(x - half, 0f), Offset(x - half, h), stroke)
                                                    }
                                                    // TOTAL & % dividers
                                                    x += sumW
                                                    drawLine(gridLineColor, Offset(x - half, 0f), Offset(x - half, h), stroke)
                                                    x += sumW
                                                    drawLine(gridLineColor, Offset(x - half, 0f), Offset(x - half, h), stroke)

                                                    // Bottom line across days + summary (inset so next row never covers it)
                                                    drawLine(gridLineColor, Offset(0f, h - half), Offset(x, h - half), stroke)

                                                    // Extra custom columns if present
                                                    if (customColumns.isNotEmpty()) {
                                                        val extraStart = x + slantGap
                                                        var ex = extraStart
                                                        drawLine(gridLineColor, Offset(ex + half, 0f), Offset(ex + half, h), stroke)
                                                        repeat(customColumns.size) {
                                                            ex += extraW
                                                            drawLine(gridLineColor, Offset(ex - half, 0f), Offset(ex - half, h), stroke)
                                                        }
                                                        drawLine(gridLineColor, Offset(extraStart, h - half), Offset(ex, h - half), stroke)
                                                    }
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlantedDateHeaderCell(
    label: String,
    isToday: Boolean,
    isHoliday: Boolean,
    isLastSlantedCell: Boolean,
    lineColor: Color,
    fillColor: Color,
    topHighlightColor: Color,
    textColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = DATE_COL_WIDTH,
    menuContent: @Composable () -> Unit
) {
    val fillPath = remember { Path() }

    Box(
        modifier = modifier
            .width(width)
            .height(HEADER_SLANT_HEIGHT)
            .drawBehind {
                val stroke = 1.85.dp.toPx()
                val slantDx = SLANT_OFFSET_X.toPx()
                val w = size.width
                val h = size.height

                fillPath.reset()
                fillPath.moveTo(0f, h)
                fillPath.lineTo(slantDx, 0f)
                fillPath.lineTo(w + slantDx, 0f)
                fillPath.lineTo(w, h)
                fillPath.close()
                drawPath(path = fillPath, color = fillColor)

                if (topHighlightColor != Color.Transparent) {
                    drawLine(
                        color = topHighlightColor,
                        start = Offset(slantDx, stroke * 1.9f),
                        end = Offset(w + slantDx, stroke * 1.9f),
                        strokeWidth = stroke * 2.2f
                    )
                }
            }
            .drawWithContent {
                drawContent()
                val stroke = 1.85.dp.toPx()
                val half = stroke / 2f
                val slantDx = SLANT_OFFSET_X.toPx()
                val w = size.width
                val h = size.height

                // Crisp dark top slanted border (inset so scroll bounds never clip it)
                drawLine(
                    color = lineColor,
                    start = Offset(slantDx, half),
                    end = Offset(w + slantDx, half),
                    strokeWidth = stroke
                )
                // Bottom grid border (inset so first data row never overlaps it)
                drawLine(
                    color = lineColor,
                    start = Offset(0f, h - half),
                    end = Offset(w, h - half),
                    strokeWidth = stroke
                )
                // Left diagonal line extending up-right
                drawLine(
                    color = lineColor,
                    start = Offset(half, h),
                    end = Offset(slantDx + half, half),
                    strokeWidth = stroke
                )
                // Closing right diagonal line on the final column
                if (isLastSlantedCell) {
                    drawLine(
                        color = lineColor,
                        start = Offset(w - half, h),
                        end = Offset(w + slantDx - half, half),
                        strokeWidth = stroke
                    )
                }
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isToday || isHoliday) FontWeight.ExtraBold else FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .offset(x = SLANT_OFFSET_X / 2)
                .graphicsLayer {
                    rotationZ = -60f
                }
        )
        menuContent()
    }
}

private fun Modifier.drawGridCellBorders(
    borderColor: Color,
    strokeDp: Dp = 1.75.dp,
    drawTop: Boolean,
    drawBottom: Boolean,
    drawLeft: Boolean,
    drawRight: Boolean
): Modifier = this.drawWithContent {
    drawContent()
    val stroke = strokeDp.toPx()
    val half = stroke / 2f
    if (drawTop) {
        drawLine(borderColor, Offset(0f, half), Offset(size.width, half), stroke)
    }
    if (drawBottom) {
        drawLine(borderColor, Offset(0f, size.height - half), Offset(size.width, size.height - half), stroke)
    }
    if (drawLeft) {
        drawLine(borderColor, Offset(half, 0f), Offset(half, size.height), stroke)
    }
    if (drawRight) {
        drawLine(borderColor, Offset(size.width - half, 0f), Offset(size.width - half, size.height), stroke)
    }
}
