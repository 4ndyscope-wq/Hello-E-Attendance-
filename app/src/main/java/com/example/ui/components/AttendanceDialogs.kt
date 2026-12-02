package com.example.ui.components

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.Student
import com.example.model.StudentIdGenerator
import kotlinx.coroutines.launch

@Composable
fun AddEditStudentDialog(
    initialStudent: Student?,
    customColumns: List<String>,
    groupName: String = "",
    existingQrCodes: Set<String> = emptySet(),
    initialQrCodePrefill: String = "",
    autoGenerateQr: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (name: String, qrCode: String, columnValues: Map<String, String>) -> Unit,
    onQuickAddColumn: (String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val autoInitialId = remember(initialStudent, initialQrCodePrefill, groupName, existingQrCodes, autoGenerateQr) {
        when {
            initialQrCodePrefill.isNotBlank() -> initialQrCodePrefill.trim()
            initialStudent != null && initialStudent.qrCode.isNotBlank() -> initialStudent.qrCode.trim()
            autoGenerateQr -> StudentIdGenerator.generateNextStudentId(groupName, existingQrCodes)
            else -> ""
        }
    }
    var name by remember(initialStudent) { mutableStateOf(initialStudent?.name.orEmpty()) }
    var qrCode by remember(initialStudent, initialQrCodePrefill) {
        mutableStateOf(autoInitialId)
    }
    var skippedQrIds by remember(initialStudent) { mutableStateOf(emptySet<String>()) }
    var showQrPreview by remember { mutableStateOf(false) }

    val columnInputs = remember(initialStudent?.id) {
        mutableStateMapOf<String, String>().apply {
            customColumns.forEach { col ->
                put(col, initialStudent?.columnValues?.get(col).orEmpty())
            }
        }
    }
    LaunchedEffect(customColumns) {
        customColumns.forEach { col ->
            if (!columnInputs.containsKey(col)) {
                columnInputs[col] = initialStudent?.columnValues?.get(col).orEmpty()
            }
        }
    }
    var newColumnDraft by remember { mutableStateOf("") }
    var showNewColumnField by remember { mutableStateOf(false) }

    val isEditing = initialStudent != null
    val normalizedQr = qrCode.trim().lowercase()
    val isDuplicateQr = normalizedQr.isNotEmpty() && existingQrCodes.contains(normalizedQr)
    val canSave = name.trim().isNotEmpty() && !isDuplicateQr

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEditing) "Edit Student" else "Add Student",
                    style = MaterialTheme.typography.headlineSmall
                )
                if (isEditing && onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_student_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete student",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text("Student Name *") },
                    placeholder = { Text("e.g., Aarav Shrestha") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_name_input")
                )

                OutlinedTextField(
                    value = qrCode,
                    onValueChange = { if (it.length <= 120) qrCode = it },
                    label = { Text("Student ID / QR Code") },
                    placeholder = { Text("e.g., EPS-101") },
                    singleLine = true,
                    isError = isDuplicateQr,
                    supportingText = {
                        Text(
                            text = if (isDuplicateQr) {
                                "This QR ID is already assigned to another student in this group."
                            } else {
                                "Auto-generated unique ID & QR code (editable anytime)."
                            }
                        )
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val updatedSkipped = if (qrCode.isNotBlank()) skippedQrIds + qrCode.trim() else skippedQrIds
                                    skippedQrIds = updatedSkipped
                                    qrCode = StudentIdGenerator.generateNextStudentId(
                                        groupName = groupName,
                                        existingQrCodes = existingQrCodes + updatedSkipped
                                    )
                                },
                                modifier = Modifier.testTag("regenerate_student_qr_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Generate new Student ID",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (qrCode.trim().isNotEmpty()) {
                                IconButton(
                                    onClick = { showQrPreview = true },
                                    modifier = Modifier.testTag("preview_student_qr_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCode2,
                                        contentDescription = "Preview QR code",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_qr_input")
                )

                val inlineBitmap = remember(qrCode) {
                    if (qrCode.trim().isNotEmpty()) QrCodeBitmap.generateQrBitmap(qrCode.trim(), 240) else null
                }
                if (inlineBitmap != null && !isDuplicateQr) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showQrPreview = true }
                            .testTag("student_qr_inline_preview")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.White)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                    .padding(4.dp)
                            ) {
                                Image(
                                    bitmap = inlineBitmap.asImageBitmap(),
                                    contentDescription = "Generated QR code for ${qrCode.trim()}",
                                    modifier = Modifier.size(56.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Generated QR Pass",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "ID: ${qrCode.trim()}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Tap to enlarge or save QR image",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (customColumns.isNotEmpty()) {
                    Text(
                        text = "Additional Columns",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                customColumns.forEach { column ->
                    OutlinedTextField(
                        value = columnInputs[column].orEmpty(),
                        onValueChange = { updated ->
                            if (updated.length <= 120) {
                                columnInputs[column] = updated
                            }
                        },
                        label = { Text(column) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("column_input_$column")
                    )
                }

                if (showNewColumnField) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newColumnDraft,
                            onValueChange = { if (it.length <= 40) newColumnDraft = it },
                            label = { Text("New Column Name") },
                            placeholder = { Text("e.g., Shift / Trade") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val trimmed = newColumnDraft.trim()
                                if (trimmed.isNotEmpty()) {
                                    onQuickAddColumn(trimmed)
                                    columnInputs[trimmed] = ""
                                    newColumnDraft = ""
                                    showNewColumnField = false
                                }
                            },
                            enabled = newColumnDraft.trim().isNotEmpty()
                        ) {
                            Text("Add")
                        }
                    }
                } else if (customColumns.size < 12) {
                    TextButton(
                        onClick = { showNewColumnField = true },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add New Column")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanedMap = columnInputs.entries
                        .filter { it.value.trim().isNotEmpty() }
                        .associate { it.key to it.value.trim() }
                    onSave(name.trim(), qrCode.trim(), cleanedMap)
                },
                enabled = canSave,
                modifier = Modifier.testTag("save_student_button")
            ) {
                Text(if (isEditing) "Save Changes" else "Add Student")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (showQrPreview && qrCode.trim().isNotEmpty()) {
        StudentQrCardDialog(
            studentName = name.trim().ifBlank { "Student" },
            groupName = groupName.ifBlank { "Student QR ID" },
            qrCode = qrCode.trim(),
            onDismiss = { showQrPreview = false }
        )
    }
}

@Composable
fun StudentQrCardDialog(
    studentName: String,
    groupName: String,
    qrCode: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val qrBitmap = remember(qrCode) { QrCodeBitmap.generateQrBitmap(qrCode, 512) }
    var saveStatus by remember(qrCode) { mutableStateOf<String?>(null) }
    var pendingPngBytes by remember { mutableStateOf<ByteArray?>(null) }

    val saveQrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val bytes = pendingPngBytes
        pendingPngBytes = null
        if (uri != null && bytes != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(bytes)
                        stream.flush()
                    } ?: error("Unable to open output file")
                }.onSuccess {
                    saveStatus = "QR card saved!"
                }.onFailure {
                    saveStatus = "Failed to save QR image"
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = studentName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = groupName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "QR code for $studentName ($qrCode)",
                            modifier = Modifier.size(192.dp)
                        )
                    } else {
                        Text(
                            text = "Unable to generate QR preview",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "ID: $qrCode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
                Text(
                    text = saveStatus
                        ?: "Scan this QR code inside the group scanner to mark attendance Present.",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (saveStatus != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (saveStatus != null) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_qr_preview_button")
            ) {
                Text("Done")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    val bytes = QrCodeBitmap.generateQrCardPngBytes(
                        studentName = studentName,
                        groupName = groupName,
                        qrCode = qrCode
                    ) ?: return@OutlinedButton
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        scope.launch {
                            QrCodeBitmap.saveQrCardToDownloads(
                                context = context,
                                studentName = studentName,
                                qrCode = qrCode,
                                pngBytes = bytes
                            ).onSuccess { saved ->
                                saveStatus = "Saved ${saved.fileName} to Downloads"
                            }.onFailure {
                                pendingPngBytes = bytes
                                saveQrLauncher.launch(QrCodeBitmap.buildSuggestedQrFileName(studentName, qrCode))
                            }
                        }
                    } else {
                        pendingPngBytes = bytes
                        saveQrLauncher.launch(QrCodeBitmap.buildSuggestedQrFileName(studentName, qrCode))
                    }
                },
                modifier = Modifier.testTag("save_qr_card_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save QR")
            }
        }
    )
}

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    placeholder: String,
    initialValue: String = "",
    confirmLabel: String = "Save",
    maxLength: Int = 40,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { if (it.length <= maxLength) value = it },
                label = { Text(label) },
                placeholder = { Text(placeholder) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dialog_text_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(value.trim()) },
                enabled = value.trim().isNotEmpty(),
                modifier = Modifier.testTag("dialog_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    isDestructive: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = { Text(message, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CreateGroupDialog(
    onDismiss: () -> Unit,
    onCreate: (groupName: String, columns: List<String>) -> Unit
) {
    var groupName by remember { mutableStateOf("") }
    var customColumnDraft by remember { mutableStateOf("") }
    val selectedColumns = remember { androidx.compose.runtime.mutableStateListOf<String>() }
    val suggestions = listOf("Phone", "Shift", "Course", "Remarks")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Create Attendance Group",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { if (it.length <= 60) groupName = it },
                    label = { Text("Group Name *") },
                    placeholder = { Text("e.g., EPS Morning Batch") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("group_name_input")
                )

                Text(
                    text = "Columns beside Student Name",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    suggestions.forEach { suggestion ->
                        val isSelected = selectedColumns.any { it.equals(suggestion, ignoreCase = true) }
                        androidx.compose.material3.FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) {
                                    selectedColumns.removeAll { it.equals(suggestion, ignoreCase = true) }
                                } else if (selectedColumns.size < 12) {
                                    selectedColumns.add(suggestion)
                                }
                            },
                            label = { Text(suggestion) }
                        )
                    }
                    selectedColumns
                        .filter { col -> suggestions.none { it.equals(col, ignoreCase = true) } }
                        .forEach { customCol ->
                            androidx.compose.material3.FilterChip(
                                selected = true,
                                onClick = { selectedColumns.remove(customCol) },
                                label = { Text("$customCol ×") }
                            )
                        }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customColumnDraft,
                        onValueChange = { if (it.length <= 40) customColumnDraft = it },
                        label = { Text("Other Column") },
                        placeholder = { Text("e.g., Batch Time") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val trimmed = customColumnDraft.trim()
                            if (trimmed.isNotEmpty() &&
                                selectedColumns.none { it.equals(trimmed, ignoreCase = true) } &&
                                selectedColumns.size < 12
                            ) {
                                selectedColumns.add(trimmed)
                                customColumnDraft = ""
                            }
                        },
                        enabled = customColumnDraft.trim().isNotEmpty()
                    ) {
                        Text("Add")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(groupName.trim(), selectedColumns.toList()) },
                enabled = groupName.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_create_group_button")
            ) {
                Text("Create Group")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
