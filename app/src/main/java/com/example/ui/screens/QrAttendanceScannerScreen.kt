package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.QrScanOutcome
import com.example.ui.AttendanceDashboardData
import com.example.ui.theme.HelloEpsWhiteSheetTheme
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QrAttendanceScannerScreen(
    data: AttendanceDashboardData,
    onSelectDay: (Int) -> Unit,
    onProcessQrCode: suspend (rawCode: String, day: Int) -> QrScanOutcome,
    onAddStudentWithQr: (String) -> Unit,
    hapticFeedbackEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var requestedPermissionOnce by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        requestedPermissionOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !requestedPermissionOnce) {
            requestedPermissionOnce = true
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var torchEnabled by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var manualIdInput by remember { mutableStateOf("") }
    var latestOutcome by remember { mutableStateOf<QrScanOutcome?>(null) }
    var lastScannedCode by remember { mutableStateOf("") }
    var lastScanTimeMillis by remember { mutableLongStateOf(0L) }
    var isProcessingScan by remember { mutableStateOf(false) }
    val sessionMarkedNames = remember { mutableStateListOf<String>() }

    val activeGroupName = data.activeBatch?.name ?: "Group"
    val selectedDayMeta = data.monthInfo.days.getOrNull(data.selectedDay - 1)
    val studentsWithQrCount = remember(data.students) {
        data.students.count { it.qrCode.isNotBlank() }
    }

    val currentSelectedDay by rememberUpdatedState(data.selectedDay)
    val currentOnProcessQr by rememberUpdatedState(onProcessQrCode)

    fun handleDetectedCode(raw: String, bypassCooldown: Boolean) {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || isProcessingScan) return
        val now = System.currentTimeMillis()
        if (!bypassCooldown && trimmed.equals(lastScannedCode, ignoreCase = true) && (now - lastScanTimeMillis) < 2500L) {
            return
        }
        lastScannedCode = trimmed
        lastScanTimeMillis = now
        isProcessingScan = true
        scope.launch {
            try {
                val outcome = currentOnProcessQr(trimmed, currentSelectedDay)
                latestOutcome = outcome
                when (outcome) {
                    is QrScanOutcome.MarkedPresent -> {
                        if (hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        val label = "${outcome.student.name} (${outcome.student.qrCode})"
                        if (!sessionMarkedNames.contains(label)) {
                            sessionMarkedNames.add(0, label)
                        }
                    }
                    is QrScanOutcome.AlreadyPresent -> {
                        if (hapticFeedbackEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    }
                    else -> Unit
                }
            } finally {
                isProcessingScan = false
            }
        }
    }

    HelloEpsWhiteSheetTheme {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Day & Group Banner Card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeGroupName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$studentsWithQrCount of ${data.students.size} students have QR IDs",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                IconButton(
                                    onClick = { if (data.selectedDay > 1) onSelectDay(data.selectedDay - 1) },
                                    enabled = data.selectedDay > 1,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = "Previous day",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = "Day ${data.selectedDay}${selectedDayMeta?.let { " (${it.dayOfWeekShort})" } ?: ""}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                IconButton(
                                    onClick = { if (data.selectedDay < data.monthInfo.daysInMonth) onSelectDay(data.selectedDay + 1) },
                                    enabled = data.selectedDay < data.monthInfo.daysInMonth,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Next day",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Live CameraX + ML Kit QR Viewfinder
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .testTag("qr_scanner_camera_card")
                ) {
                    if (hasCameraPermission) {
                        var cameraError by remember { mutableStateOf<String?>(null) }
                        var isCameraBound by remember { mutableStateOf(false) }

                        val barcodeScanner = remember {
                            runCatching {
                                val options = BarcodeScannerOptions.Builder()
                                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                    .build()
                                BarcodeScanning.getClient(options)
                            }.onFailure { err ->
                                cameraError = err.localizedMessage ?: "QR scanner engine unavailable on this device."
                            }.getOrNull()
                        }
                        val cameraController = remember {
                            runCatching {
                                LifecycleCameraController(context).apply {
                                    setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
                                }
                            }.onFailure { err ->
                                cameraError = err.localizedMessage ?: "Camera unavailable on this device."
                            }.getOrNull()
                        }

                        LaunchedEffect(useFrontCamera, cameraController) {
                            val controller = cameraController ?: return@LaunchedEffect
                            val selector = if (useFrontCamera) {
                                CameraSelector.DEFAULT_FRONT_CAMERA
                            } else {
                                CameraSelector.DEFAULT_BACK_CAMERA
                            }
                            runCatching {
                                controller.cameraSelector = selector
                            }.onFailure { err ->
                                cameraError = err.localizedMessage ?: "Selected camera is not available."
                            }
                            if (useFrontCamera) torchEnabled = false
                        }

                        LaunchedEffect(torchEnabled, isCameraBound, cameraController) {
                            val controller = cameraController ?: return@LaunchedEffect
                            if (isCameraBound) {
                                runCatching {
                                    controller.enableTorch(torchEnabled)
                                }
                            }
                        }

                        if (cameraController != null && barcodeScanner != null) {
                            DisposableEffect(lifecycleOwner, cameraController, barcodeScanner) {
                                val mainExecutor = ContextCompat.getMainExecutor(context)
                                runCatching {
                                    cameraController.setImageAnalysisAnalyzer(
                                        mainExecutor,
                                        MlKitAnalyzer(
                                            listOf(barcodeScanner),
                                            CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED,
                                            mainExecutor
                                        ) { result ->
                                            val barcodes = result?.getValue(barcodeScanner)
                                            val scannedValue = barcodes?.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                            if (!scannedValue.isNullOrBlank()) {
                                                handleDetectedCode(scannedValue, bypassCooldown = false)
                                            }
                                        }
                                    )
                                    cameraController.bindToLifecycle(lifecycleOwner)
                                    isCameraBound = true
                                }.onFailure { err ->
                                    cameraError = err.localizedMessage ?: "Unable to start camera preview."
                                }
                                onDispose {
                                    isCameraBound = false
                                    runCatching { cameraController.clearImageAnalysisAnalyzer() }
                                    runCatching { cameraController.unbind() }
                                    runCatching { barcodeScanner.close() }
                                }
                            }
                        }

                        if (cameraError != null || cameraController == null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Camera Preview Unavailable",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = cameraError ?: "Use Quick Check-In by Student ID below to mark attendance.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize()) {
                                AndroidView(
                                    factory = { ctx ->
                                        PreviewView(ctx).apply {
                                            controller = cameraController
                                            scaleType = PreviewView.ScaleType.FILL_CENTER
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Viewfinder corner guides
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val boxSize = size.minDimension * 0.62f
                                    val left = (size.width - boxSize) / 2f
                                    val top = (size.height - boxSize) / 2f
                                    val right = left + boxSize
                                    val bottom = top + boxSize
                                    val corner = 28.dp.toPx()
                                    val stroke = 4.dp.toPx()
                                    val guideColor = Color.White

                                    // Top-Left
                                    drawLine(guideColor, Offset(left, top + corner), Offset(left, top), stroke, StrokeCap.Round)
                                    drawLine(guideColor, Offset(left, top), Offset(left + corner, top), stroke, StrokeCap.Round)
                                    // Top-Right
                                    drawLine(guideColor, Offset(right - corner, top), Offset(right, top), stroke, StrokeCap.Round)
                                    drawLine(guideColor, Offset(right, top), Offset(right, top + corner), stroke, StrokeCap.Round)
                                    // Bottom-Left
                                    drawLine(guideColor, Offset(left, bottom - corner), Offset(left, bottom), stroke, StrokeCap.Round)
                                    drawLine(guideColor, Offset(left, bottom), Offset(left + corner, bottom), stroke, StrokeCap.Round)
                                    // Bottom-Right
                                    drawLine(guideColor, Offset(right - corner, bottom), Offset(right, bottom), stroke, StrokeCap.Round)
                                    drawLine(guideColor, Offset(right, bottom), Offset(right, bottom - corner), stroke, StrokeCap.Round)
                                }

                                // Top overlay controls (Torch & Camera switch)
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (!useFrontCamera) {
                                        FilledTonalIconButton(
                                            onClick = { torchEnabled = !torchEnabled },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(
                                                imageVector = if (torchEnabled) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                                                contentDescription = if (torchEnabled) "Turn off flashlight" else "Turn on flashlight"
                                            )
                                        }
                                    }
                                    FilledTonalIconButton(
                                        onClick = { useFrontCamera = !useFrontCamera },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Cameraswitch,
                                            contentDescription = "Switch camera"
                                        )
                                    }
                                }

                                // Bottom viewfinder hint pill
                                Surface(
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.65f),
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 12.dp)
                                ) {
                                    Text(
                                        text = "Point camera at a student QR code",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Camera Access Needed for QR Scan",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Allow camera access to scan student QR cards in $activeGroupName, or type a Student ID below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                    modifier = Modifier.testTag("grant_camera_permission_button")
                                ) {
                                    Text("Allow Camera")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val settingsIntent = Intent(
                                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", context.packageName, null)
                                        )
                                        context.startActivity(settingsIntent)
                                    }
                                ) {
                                    Text("Settings")
                                }
                            }
                        }
                    }
                }

                // Scan Outcome Feedback Banner
                latestOutcome?.let { outcome ->
                    ScanOutcomeCard(
                        outcome = outcome,
                        groupName = activeGroupName,
                        onAddStudentWithQr = onAddStudentWithQr
                    )
                }

                // Manual Student ID / QR Check-In Fallback
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Quick Check-In by Student ID",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = manualIdInput,
                                onValueChange = { if (it.length <= 120) manualIdInput = it },
                                label = { Text("Enter Student ID / QR") },
                                placeholder = { Text("e.g., EPS-101") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        val code = manualIdInput.trim()
                                        if (code.isNotEmpty()) {
                                            manualIdInput = ""
                                            handleDetectedCode(code, bypassCooldown = true)
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("manual_qr_id_input")
                            )
                            Button(
                                onClick = {
                                    val code = manualIdInput.trim()
                                    if (code.isNotEmpty()) {
                                        manualIdInput = ""
                                        handleDetectedCode(code, bypassCooldown = true)
                                    }
                                },
                                enabled = manualIdInput.trim().isNotEmpty() && !isProcessingScan,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                                modifier = Modifier.testTag("manual_qr_checkin_button")
                            ) {
                                Text("Mark P")
                            }
                        }
                    }
                }

                // Session Marked Students Summary
                if (sessionMarkedNames.isNotEmpty()) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Marked This Session (${sessionMarkedNames.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                sessionMarkedNames.forEach { label ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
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
private fun ScanOutcomeCard(
    outcome: QrScanOutcome,
    groupName: String,
    onAddStudentWithQr: (String) -> Unit
) {
    val containerColor: Color
    val contentColor: Color
    val icon = when (outcome) {
        is QrScanOutcome.MarkedPresent -> {
            containerColor = MaterialTheme.colorScheme.secondaryContainer
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            Icons.Default.CheckCircle
        }
        is QrScanOutcome.AlreadyPresent -> {
            containerColor = MaterialTheme.colorScheme.primaryContainer
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            Icons.Default.Info
        }
        is QrScanOutcome.NotFound, is QrScanOutcome.Error -> {
            containerColor = MaterialTheme.colorScheme.errorContainer
            contentColor = MaterialTheme.colorScheme.onErrorContainer
            Icons.Default.ErrorOutline
        }
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("qr_scan_outcome_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                val title = when (outcome) {
                    is QrScanOutcome.MarkedPresent -> "Present Marked: ${outcome.student.name}"
                    is QrScanOutcome.AlreadyPresent -> "Already Present: ${outcome.student.name}"
                    is QrScanOutcome.NotFound -> "No Match in $groupName"
                    is QrScanOutcome.Error -> "Scan Error"
                }
                val subtitle = when (outcome) {
                    is QrScanOutcome.MarkedPresent -> "ID: ${outcome.student.qrCode} · Day ${outcome.day} ticked"
                    is QrScanOutcome.AlreadyPresent -> "ID: ${outcome.student.qrCode} · Day ${outcome.day} already Present"
                    is QrScanOutcome.NotFound -> "QR ID \"${outcome.scannedCode}\" is not assigned to any student in this group."
                    is QrScanOutcome.Error -> outcome.message
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = contentColor
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.9f)
                )
            }
            if (outcome is QrScanOutcome.NotFound && outcome.scannedCode.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { onAddStudentWithQr(outcome.scannedCode) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("add_student_from_qr_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }
    }
}
