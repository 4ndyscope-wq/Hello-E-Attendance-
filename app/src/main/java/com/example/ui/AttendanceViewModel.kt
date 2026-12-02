package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferencesRepository
import com.example.data.AppSettingsState
import com.example.data.AttendanceRepository
import com.example.model.AttendanceRecord
import com.example.model.Batch
import com.example.model.MonthDetector
import com.example.model.MonthInfo
import com.example.model.QrScanOutcome
import com.example.model.Student
import com.example.model.StudentIdGenerator
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AttendanceDashboardData(
    val batches: List<Batch> = emptyList(),
    val activeBatch: Batch? = null,
    val monthInfo: MonthInfo = MonthDetector.buildMonthInfo(
        MonthDetector.currentYearMonth().first,
        MonthDetector.currentYearMonth().second
    ),
    val selectedDay: Int = MonthDetector.currentDayOfMonth(),
    val students: List<Student> = emptyList(),
    val recordsByStudentId: Map<String, AttendanceRecord> = emptyMap(),
    val searchQuery: String = "",
    val isBusy: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModel(
    private val repository: AttendanceRepository,
    private val currentUserId: String,
    private val appPreferences: AppPreferencesRepository? = null
) : ViewModel() {

    private val initialYm = MonthDetector.currentYearMonth()
    private val _selectedYearMonth = MutableStateFlow(initialYm)
    private val _selectedDay = MutableStateFlow(MonthDetector.currentDayOfMonth())
    private val _selectedBatchId = MutableStateFlow<String?>(null)
    private val _searchQuery = MutableStateFlow("")
    private val _isBusy = MutableStateFlow(false)
    private val _fallbackSettings = MutableStateFlow(AppSettingsState())

    val settingsState: StateFlow<AppSettingsState> = (
        appPreferences?.settingsFlow ?: _fallbackSettings
    ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = AppSettingsState()
    )

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val cleanedRollNoBatchIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private val syncedLockedRecordKeys = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private val batchesState: StateFlow<UiState<List<Batch>>> =
        repository.observeBatches(currentUserId)
            .map<List<Batch>, UiState<List<Batch>>> { batches ->
                val cleanedBatches = batches.map { batch ->
                    val filteredCols = batch.customColumns.filterNot {
                        it.equals("Roll No", ignoreCase = true) || it.equals("RollNo", ignoreCase = true)
                    }
                    if (filteredCols.size != batch.customColumns.size) {
                        if (cleanedRollNoBatchIds.add(batch.id)) {
                            viewModelScope.launch {
                                repository.updateBatchColumns(currentUserId, batch.id, filteredCols)
                            }
                        }
                        batch.copy(customColumns = filteredCols)
                    } else {
                        batch
                    }
                }
                UiState.Success(cleanedBatches)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing batches", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load institute groups"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val activeBatchFlow: StateFlow<Batch?> =
        combine(batchesState, _selectedBatchId) { state, requestedId ->
            val list = (state as? UiState.Success)?.data ?: return@combine null
            if (requestedId != null) {
                list.firstOrNull { it.id == requestedId } ?: list.firstOrNull()
            } else {
                list.firstOrNull()
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    private val monthInfoFlow: StateFlow<MonthInfo> = combine(
        _selectedYearMonth,
        settingsState
    ) { (year, month), settings ->
        MonthDetector.buildMonthInfo(year, month, saturdayHoliday = settings.saturdayHolidayEnabled)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = MonthDetector.buildMonthInfo(initialYm.first, initialYm.second)
    )

    private val studentsState: StateFlow<UiState<List<Student>>> =
        activeBatchFlow.flatMapLatest { batch ->
            if (batch == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeStudents(currentUserId, batch.id)
                    .map<List<Student>, UiState<List<Student>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing students", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load students"))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val attendanceState: StateFlow<UiState<Map<String, AttendanceRecord>>> =
        combine(activeBatchFlow, monthInfoFlow) { batch, monthInfo ->
            batch?.id to monthInfo.monthKey
        }.flatMapLatest { (batchId, monthKey) ->
            if (batchId == null) {
                flowOf(UiState.Success(emptyMap()))
            } else {
                repository.observeMonthAttendance(currentUserId, batchId, monthKey)
                    .map<List<AttendanceRecord>, UiState<Map<String, AttendanceRecord>>> { list ->
                        val normalized = list.map { record ->
                            val missingPresent = record.lockedDays.filter { it !in record.presentDays }
                            if (missingPresent.isNotEmpty()) {
                                val mergedPresent = (record.presentDays + missingPresent)
                                    .distinct()
                                    .sorted()
                                    .take(31)
                                val syncKey = "${record.id}:${record.lockedDays.joinToString(",")}"
                                if (syncedLockedRecordKeys.add(syncKey)) {
                                    viewModelScope.launch {
                                        missingPresent.forEach { missingDay ->
                                            repository.setAttendanceDayAndLock(
                                                userId = currentUserId,
                                                batchId = batchId,
                                                studentId = record.studentId,
                                                monthKey = monthKey,
                                                day = missingDay.toInt().coerceIn(1, 31),
                                                markPresent = true,
                                                lock = true,
                                                existingRecord = record.copy(presentDays = mergedPresent)
                                            )
                                        }
                                    }
                                }
                                record.copy(presentDays = mergedPresent)
                            } else {
                                record
                            }
                        }
                        UiState.Success(normalized.associateBy { it.studentId })
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing attendance", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load attendance"))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val selectionFlow = combine(
        activeBatchFlow,
        monthInfoFlow,
        _selectedDay,
        _searchQuery,
        _isBusy
    ) { activeBatch, monthInfo, day, query, busy ->
        SelectionSnapshot(
            activeBatch = activeBatch,
            monthInfo = monthInfo,
            selectedDay = day.coerceIn(1, monthInfo.daysInMonth),
            searchQuery = query,
            isBusy = busy
        )
    }

    val uiState: StateFlow<UiState<AttendanceDashboardData>> = combine(
        batchesState,
        studentsState,
        attendanceState,
        selectionFlow
    ) { bState, sState, aState, sel ->
        when {
            bState is UiState.Error -> UiState.Error(bState.message)
            sState is UiState.Error -> UiState.Error(sState.message)
            aState is UiState.Error -> UiState.Error(aState.message)
            bState is UiState.Loading -> UiState.Loading
            else -> {
                val batches = (bState as? UiState.Success)?.data ?: emptyList()
                val students = (sState as? UiState.Success)?.data ?: emptyList()
                val records = (aState as? UiState.Success)?.data ?: emptyMap()
                UiState.Success(
                    AttendanceDashboardData(
                        batches = batches,
                        activeBatch = sel.activeBatch,
                        monthInfo = sel.monthInfo,
                        selectedDay = sel.selectedDay,
                        students = students,
                        recordsByStudentId = records,
                        searchQuery = sel.searchQuery,
                        isBusy = sel.isBusy
                    )
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    private data class SelectionSnapshot(
        val activeBatch: Batch?,
        val monthInfo: MonthInfo,
        val selectedDay: Int,
        val searchQuery: String,
        val isBusy: Boolean
    )

    val currentUserEmailOrName: StateFlow<String> = MutableStateFlow(currentUserId).asStateFlow()

    fun selectMonthDelta(delta: Int) {
        val current = _selectedYearMonth.value
        val next = MonthDetector.shiftMonth(current.first, current.second, delta)
        _selectedYearMonth.value = next
        val nextInfo = MonthDetector.buildMonthInfo(
            next.first,
            next.second,
            saturdayHoliday = settingsState.value.saturdayHolidayEnabled
        )
        _selectedDay.value = if (nextInfo.isCurrentMonth) nextInfo.todayDayOfMonth else 1
    }

    fun jumpToCurrentMonth() {
        val nowYm = MonthDetector.currentYearMonth()
        _selectedYearMonth.value = nowYm
        _selectedDay.value = MonthDetector.currentDayOfMonth()
    }

    fun selectDay(day: Int) {
        val maxDay = monthInfoFlow.value.daysInMonth
        _selectedDay.value = day.coerceIn(1, maxDay)
    }

    fun selectBatch(batchId: String) {
        _selectedBatchId.value = batchId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateProfileLabels(instituteName: String, roleLabel: String) {
        viewModelScope.launch {
            if (appPreferences != null) {
                appPreferences.updateProfileLabels(instituteName, roleLabel)
            } else {
                _fallbackSettings.value = _fallbackSettings.value.copy(
                    instituteName = instituteName.trim().ifEmpty { "Hello EPS Education Institute" },
                    teacherRoleLabel = roleLabel.trim().ifEmpty { "Educator · Attendance Admin" }
                )
            }
            _toastEvents.tryEmit("Profile preferences saved")
        }
    }

    fun setSaturdayHolidayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (appPreferences != null) {
                appPreferences.setSaturdayHolidayEnabled(enabled)
            } else {
                _fallbackSettings.value = _fallbackSettings.value.copy(saturdayHolidayEnabled = enabled)
            }
        }
    }

    fun setAutoGenerateStudentId(enabled: Boolean) {
        viewModelScope.launch {
            if (appPreferences != null) {
                appPreferences.setAutoGenerateStudentId(enabled)
            } else {
                _fallbackSettings.value = _fallbackSettings.value.copy(autoGenerateStudentId = enabled)
            }
        }
    }

    fun setShowQrBadgesInDailyList(enabled: Boolean) {
        viewModelScope.launch {
            if (appPreferences != null) {
                appPreferences.setShowQrBadgesInDailyList(enabled)
            } else {
                _fallbackSettings.value = _fallbackSettings.value.copy(showQrBadgesInDailyList = enabled)
            }
        }
    }

    fun setScannerHapticEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (appPreferences != null) {
                appPreferences.setScannerHapticEnabled(enabled)
            } else {
                _fallbackSettings.value = _fallbackSettings.value.copy(scannerHapticEnabled = enabled)
            }
        }
    }

    fun toggleStudentAttendance(studentId: String, day: Int, markPresent: Boolean) {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        val batchId = data.activeBatch?.id ?: return
        val existing = data.recordsByStudentId[studentId]
        val studentName = data.students.firstOrNull { it.id == studentId }?.name ?: "Student"
        if (existing?.lockedDays?.contains(day.toLong()) == true) {
            _toastEvents.tryEmit("Day $day is locked for $studentName — long press to unlock")
            return
        }
        viewModelScope.launch {
            repository.setAttendanceDay(
                userId = currentUserId,
                batchId = batchId,
                studentId = studentId,
                monthKey = data.monthInfo.monthKey,
                day = day,
                markPresent = markPresent,
                existingRecord = existing
            ).onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to update attendance")
            }
        }
    }

    fun setAttendanceFromLockedOption(studentId: String, day: Int, markPresent: Boolean) {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        val batchId = data.activeBatch?.id ?: return
        val existing = data.recordsByStudentId[studentId]
        val studentName = data.students.firstOrNull { it.id == studentId }?.name ?: "Student"
        viewModelScope.launch {
            repository.setAttendanceDayAndLock(
                userId = currentUserId,
                batchId = batchId,
                studentId = studentId,
                monthKey = data.monthInfo.monthKey,
                day = day,
                markPresent = markPresent,
                lock = markPresent,
                existingRecord = existing
            ).onSuccess {
                _toastEvents.tryEmit(
                    if (markPresent) "Ticked & locked Day $day Present for $studentName"
                    else "Unticked & unlocked Day $day (Absent) for $studentName"
                )
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to update attendance")
            }
        }
    }

    fun toggleAttendanceLock(studentId: String, day: Int) {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        val batchId = data.activeBatch?.id ?: return
        val existing = data.recordsByStudentId[studentId]
        val studentName = data.students.firstOrNull { it.id == studentId }?.name ?: "Student"
        val currentlyLocked = existing?.lockedDays?.contains(day.toLong()) == true
        // 1st long press: tick Present & Lock. 2nd long press: untick Absent & Unlock.
        val nextPresent = !currentlyLocked
        val nextLock = !currentlyLocked
        viewModelScope.launch {
            repository.setAttendanceDayAndLock(
                userId = currentUserId,
                batchId = batchId,
                studentId = studentId,
                monthKey = data.monthInfo.monthKey,
                day = day,
                markPresent = nextPresent,
                lock = nextLock,
                existingRecord = existing
            ).onSuccess {
                _toastEvents.tryEmit(
                    if (nextLock) "Ticked & locked Day $day Present for $studentName"
                    else "Unticked & unlocked Day $day (Absent) for $studentName"
                )
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to update lock")
            }
        }
    }

    fun unlockAttendanceCell(studentId: String, day: Int) {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        val batchId = data.activeBatch?.id ?: return
        val existing = data.recordsByStudentId[studentId] ?: return
        val studentName = data.students.firstOrNull { it.id == studentId }?.name ?: "Student"
        viewModelScope.launch {
            repository.setAttendanceDayLock(
                userId = currentUserId,
                batchId = batchId,
                studentId = studentId,
                monthKey = data.monthInfo.monthKey,
                day = day,
                lock = false,
                existingRecord = existing
            ).onSuccess {
                _toastEvents.tryEmit("Unlocked Day $day for $studentName")
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to unlock")
            }
        }
    }

    fun markAllForDay(day: Int, markPresent: Boolean) {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        val batchId = data.activeBatch?.id ?: return
        if (data.students.isEmpty()) return
        val validDay = day.coerceIn(1, data.monthInfo.daysInMonth)
        viewModelScope.launch {
            _isBusy.value = true
            repository.markAllStudentsForDay(
                userId = currentUserId,
                batchId = batchId,
                monthKey = data.monthInfo.monthKey,
                day = validDay,
                markPresent = markPresent,
                students = data.students,
                recordsByStudentId = data.recordsByStudentId
            ).onSuccess { skippedLocked ->
                val lockedNote = if (skippedLocked > 0) " ($skippedLocked locked skipped)" else ""
                _toastEvents.tryEmit(
                    if (markPresent) "Marked Present on Day $validDay$lockedNote"
                    else "Unticked Day $validDay$lockedNote"
                )
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Bulk update failed")
            }
            _isBusy.value = false
        }
    }

    fun markAllForSelectedDay(markPresent: Boolean) {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        markAllForDay(data.selectedDay, markPresent)
    }

    fun addStudent(name: String, qrCode: String = "", columnValues: Map<String, String>) {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        val batchId = data.activeBatch?.id ?: return
        val trimmedQr = qrCode.trim().ifEmpty {
            if (settingsState.value.autoGenerateStudentId) {
                StudentIdGenerator.generateNextStudentId(
                    groupName = data.activeBatch.name,
                    existingQrCodes = data.students.map { it.qrCode }
                )
            } else {
                ""
            }
        }.take(120)
        if (trimmedQr.isNotEmpty() && data.students.any { it.matchesQrCode(trimmedQr) }) {
            _toastEvents.tryEmit("Student ID / QR \"$trimmedQr\" is already assigned in this group")
            return
        }
        val nextSortOrder = (data.students.maxOfOrNull { it.sortOrder } ?: 0L) + 1L
        viewModelScope.launch {
            _isBusy.value = true
            repository.addStudent(
                userId = currentUserId,
                batchId = batchId,
                name = name,
                qrCode = trimmedQr,
                columnValues = columnValues,
                sortOrder = nextSortOrder
            ).onSuccess {
                val suffix = if (trimmedQr.isNotEmpty()) " ($trimmedQr)" else ""
                _toastEvents.tryEmit("Added ${name.trim()}$suffix")
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Could not add student")
            }
            _isBusy.value = false
        }
    }

    fun generateMissingStudentQrIds() {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        val batch = data.activeBatch ?: return
        val missingStudents = data.students.filter { it.qrCode.isBlank() }
        if (missingStudents.isEmpty()) {
            _toastEvents.tryEmit("All students already have a Student ID & QR")
            return
        }
        val generatedIds = StudentIdGenerator.generateBatchMissingIds(
            groupName = batch.name,
            existingQrCodes = data.students.map { it.qrCode },
            count = missingStudents.size
        )
        viewModelScope.launch {
            _isBusy.value = true
            var updatedCount = 0
            var lastError: Throwable? = null
            missingStudents.forEachIndexed { index, student ->
                val newId = generatedIds.getOrNull(index) ?: return@forEachIndexed
                repository.updateStudent(
                    userId = currentUserId,
                    batchId = batch.id,
                    studentId = student.id,
                    name = student.name,
                    qrCode = newId,
                    columnValues = student.columnValues
                ).onSuccess {
                    updatedCount++
                }.onFailure { err ->
                    lastError = err
                }
            }
            if (updatedCount > 0) {
                _toastEvents.tryEmit(
                    "Generated Student ID & QR for $updatedCount student${if (updatedCount == 1) "" else "s"}"
                )
            } else {
                _toastEvents.tryEmit(lastError?.localizedMessage ?: "Failed to generate Student IDs")
            }
            _isBusy.value = false
        }
    }

    fun updateStudent(studentId: String, name: String, qrCode: String = "", columnValues: Map<String, String>) {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        val batchId = data.activeBatch?.id ?: return
        val trimmedQr = qrCode.trim().take(120)
        if (trimmedQr.isNotEmpty() && data.students.any { it.id != studentId && it.matchesQrCode(trimmedQr) }) {
            _toastEvents.tryEmit("Student ID / QR \"$trimmedQr\" is already assigned to another student")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateStudent(
                userId = currentUserId,
                batchId = batchId,
                studentId = studentId,
                name = name,
                qrCode = trimmedQr,
                columnValues = columnValues
            ).onSuccess {
                _toastEvents.tryEmit("Updated ${name.trim()}")
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Could not update student")
            }
            _isBusy.value = false
        }
    }

    suspend fun markStudentPresentByQr(rawCode: String, day: Int? = null): QrScanOutcome {
        val trimmed = rawCode.trim()
        if (trimmed.isEmpty()) return QrScanOutcome.NotFound("")
        val data = (uiState.value as? UiState.Success)?.data
            ?: return QrScanOutcome.Error("Attendance register is still loading")
        val batchId = data.activeBatch?.id
            ?: return QrScanOutcome.Error("No active group selected")
        val targetDay = (day ?: data.selectedDay).coerceIn(1, data.monthInfo.daysInMonth)
        val student = data.students.firstOrNull { it.matchesQrCode(trimmed) }
            ?: return QrScanOutcome.NotFound(trimmed)

        val existing = data.recordsByStudentId[student.id]
        val dayLong = targetDay.toLong()
        val alreadyPresent = (existing?.presentDays?.contains(dayLong) == true) ||
            (existing?.lockedDays?.contains(dayLong) == true)
        if (alreadyPresent) {
            return QrScanOutcome.AlreadyPresent(student, targetDay)
        }

        val result = repository.setAttendanceDay(
            userId = currentUserId,
            batchId = batchId,
            studentId = student.id,
            monthKey = data.monthInfo.monthKey,
            day = targetDay,
            markPresent = true,
            existingRecord = existing
        )
        return result.fold(
            onSuccess = { QrScanOutcome.MarkedPresent(student, targetDay) },
            onFailure = { err -> QrScanOutcome.Error(err.localizedMessage ?: "Failed to save attendance") }
        )
    }

    fun deleteStudent(student: Student) {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        val batchId = data.activeBatch?.id ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteStudent(
                userId = currentUserId,
                batchId = batchId,
                studentId = student.id
            ).onSuccess {
                _toastEvents.tryEmit("Removed ${student.name}")
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Could not remove student")
            }
            _isBusy.value = false
        }
    }

    fun addCustomColumn(columnName: String) {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        val batch = data.activeBatch ?: return
        val trimmed = columnName.trim().take(40)
        if (trimmed.isBlank()) return
        if (batch.customColumns.any { it.equals(trimmed, ignoreCase = true) }) {
            _toastEvents.tryEmit("Column \"$trimmed\" already exists")
            return
        }
        if (batch.customColumns.size >= 12) {
            _toastEvents.tryEmit("Maximum 12 custom columns allowed per batch")
            return
        }
        val nextCols = batch.customColumns + trimmed
        viewModelScope.launch {
            repository.updateBatchColumns(currentUserId, batch.id, nextCols)
                .onSuccess { _toastEvents.tryEmit("Column \"$trimmed\" added") }
                .onFailure { err -> _toastEvents.tryEmit(err.localizedMessage ?: "Failed to add column") }
        }
    }

    fun renameCustomColumn(oldName: String, newName: String) {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        val batch = data.activeBatch ?: return
        val trimmed = newName.trim().take(40)
        if (trimmed.isBlank() || trimmed == oldName) return
        val nextCols = batch.customColumns.map { if (it == oldName) trimmed else it }.distinctBy { it.lowercase() }
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateBatchColumns(currentUserId, batch.id, nextCols)
                .onSuccess {
                    // Migrate existing student columnValues keys
                    data.students.forEach { stu ->
                        if (stu.columnValues.containsKey(oldName)) {
                            val updatedMap = stu.columnValues.toMutableMap().apply {
                                val v = remove(oldName)
                                if (v != null) put(trimmed, v)
                            }
                            repository.updateStudent(currentUserId, batch.id, stu.id, stu.name, stu.qrCode, updatedMap)
                        }
                    }
                    _toastEvents.tryEmit("Renamed column to \"$trimmed\"")
                }
                .onFailure { err -> _toastEvents.tryEmit(err.localizedMessage ?: "Failed to rename column") }
            _isBusy.value = false
        }
    }

    fun removeCustomColumn(columnName: String) {
        val data = (uiState.value as? UiState.Success)?.data ?: return
        val batch = data.activeBatch ?: return
        val nextCols = batch.customColumns.filterNot { it == columnName }
        viewModelScope.launch {
            repository.updateBatchColumns(currentUserId, batch.id, nextCols)
                .onSuccess { _toastEvents.tryEmit("Removed column \"$columnName\"") }
                .onFailure { err -> _toastEvents.tryEmit(err.localizedMessage ?: "Failed to remove column") }
        }
    }

    fun createBatch(name: String, columns: List<String>, onCreated: (String) -> Unit = {}) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.createBatch(currentUserId, trimmed, columns)
                .onSuccess { newId ->
                    _selectedBatchId.value = newId
                    _toastEvents.tryEmit("Created group \"$trimmed\"")
                    onCreated(newId)
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not create group")
                }
            _isBusy.value = false
        }
    }

    fun renameBatch(batch: Batch, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            repository.updateBatch(currentUserId, batch.id, trimmed, batch.customColumns)
                .onSuccess { _toastEvents.tryEmit("Renamed batch to \"$trimmed\"") }
                .onFailure { err -> _toastEvents.tryEmit(err.localizedMessage ?: "Could not rename batch") }
        }
    }

    fun deleteBatch(batch: Batch) {
        viewModelScope.launch {
            if (_selectedBatchId.value == batch.id) {
                _selectedBatchId.value = null
            }
            repository.deleteBatch(currentUserId, batch.id)
                .onSuccess { _toastEvents.tryEmit("Deleted group \"${batch.name}\"") }
                .onFailure { err -> _toastEvents.tryEmit(err.localizedMessage ?: "Could not delete group") }
        }
    }

    fun buildMonthlyCsvReport(): String {
        val data = (uiState.value as? UiState.Success)?.data ?: return ""
        val batch = data.activeBatch ?: return ""
        val month = data.monthInfo
        val cols = batch.customColumns
        val sb = StringBuilder()

        val hasQrIds = data.students.any { it.qrCode.isNotBlank() }

        // Header
        sb.append("Student Name")
        if (hasQrIds) sb.append(",Student ID / QR")
        cols.forEach { sb.append(",").append(escapeCsv(it)) }
        for (d in 1..month.daysInMonth) {
            sb.append(",Day $d")
        }
        sb.append(",Present Days,Attendance %\n")

        // Rows
        for (student in data.students) {
            val rec = data.recordsByStudentId[student.id]
            val presentSet = (rec?.presentDays.orEmpty() + rec?.lockedDays.orEmpty())
                .map { it.toInt() }
                .filter { it in 1..month.daysInMonth }
                .toSet()
            sb.append(escapeCsv(student.name))
            if (hasQrIds) sb.append(",").append(escapeCsv(student.qrCode))
            cols.forEach { col ->
                sb.append(",").append(escapeCsv(student.columnValues[col].orEmpty()))
            }
            for (d in 1..month.daysInMonth) {
                sb.append(if (d in presentSet) ",P" else ",A")
            }
            val pct = month.calculateAttendancePercent(presentSet.size)
            sb.append(",${presentSet.size},$pct%\n")
        }
        return sb.toString()
    }

    private fun escapeCsv(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private companion object {
        const val TAG = "AttendanceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
