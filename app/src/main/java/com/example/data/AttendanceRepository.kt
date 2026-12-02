package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AttendanceRecord
import com.example.model.Batch
import com.example.model.Student
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

class AttendanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val recordMutexes = ConcurrentHashMap<String, Mutex>()

    private fun mutexFor(docPath: String): Mutex =
        recordMutexes.computeIfAbsent(docPath) { Mutex() }

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user write." }
        }
        return uid
    }

    fun observeBatches(userId: String): Flow<List<Batch>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/batches"
        emitAll(
            db.collection("users").document(uid).collection("batches")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Batch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureDefaultBatch(userId: String): Result<String> {
        val path = "users/$userId/batches/default_batch"
        return try {
            val uid = requireUserId(userId)
            val batchesCol = db.collection("users").document(uid).collection("batches")
            val existing = batchesCol.limit(1).get().await()
            if (!existing.isEmpty) {
                return Result.success(existing.documents.first().id)
            }
            val defaultRef = batchesCol.document("default_batch")
            val payload = mapOf(
                "userId" to uid,
                "name" to "Hello E-Attendance · Main Group",
                "customColumns" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            defaultRef.set(payload).await()
            Result.success(defaultRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createBatch(
        userId: String,
        name: String,
        customColumns: List<String>
    ): Result<String> {
        val trimmedName = name.trim()
        val sanitizedColumns = sanitizeColumns(customColumns)
        var docPath = "users/$userId/batches"
        return try {
            require(trimmedName.length in 1..60) { "Batch name must be 1 to 60 characters" }
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid).collection("batches").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to trimmedName,
                "customColumns" to sanitizedColumns,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBatch(
        userId: String,
        batchId: String,
        name: String,
        customColumns: List<String>
    ): Result<Unit> {
        val trimmedName = name.trim()
        val sanitizedColumns = sanitizeColumns(customColumns)
        val docPath = "users/$userId/batches/$batchId"
        return try {
            require(batchId.isNotBlank()) { "Batch ID must not be blank" }
            require(trimmedName.length in 1..60) { "Batch name must be 1 to 60 characters" }
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("batches").document(batchId)
                .update(
                    mapOf(
                        "name" to trimmedName,
                        "customColumns" to sanitizedColumns,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBatchColumns(
        userId: String,
        batchId: String,
        customColumns: List<String>
    ): Result<Unit> {
        val sanitizedColumns = sanitizeColumns(customColumns)
        val docPath = "users/$userId/batches/$batchId"
        return try {
            require(batchId.isNotBlank()) { "Batch ID must not be blank" }
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("batches").document(batchId)
                .update(
                    mapOf(
                        "customColumns" to sanitizedColumns,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBatch(userId: String, batchId: String): Result<Unit> {
        val docPath = "users/$userId/batches/$batchId"
        return try {
            require(batchId.isNotBlank()) { "Batch ID must not be blank" }
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("batches").document(batchId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeStudents(userId: String, batchId: String): Flow<List<Student>> = flow {
        val uid = requireUserId(userId)
        require(batchId.isNotBlank()) { "Batch ID must not be blank" }
        val path = "users/$uid/batches/$batchId/students"
        emitAll(
            db.collection("users").document(uid)
                .collection("batches").document(batchId)
                .collection("students")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Student::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy<Student> { it.sortOrder }.thenBy { it.name.lowercase() })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addStudent(
        userId: String,
        batchId: String,
        name: String,
        qrCode: String = "",
        columnValues: Map<String, String>,
        sortOrder: Long
    ): Result<String> {
        val trimmedName = name.trim()
        val trimmedQr = qrCode.trim().take(120)
        val sanitizedValues = sanitizeColumnValues(columnValues)
        var docPath = "users/$userId/batches/$batchId/students"
        return try {
            require(batchId.isNotBlank()) { "Batch ID must not be blank" }
            require(trimmedName.length in 1..80) { "Student name must be 1 to 80 characters" }
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
                .collection("batches").document(batchId)
                .collection("students").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "batchId" to batchId,
                "name" to trimmedName,
                "qrCode" to trimmedQr,
                "columnValues" to sanitizedValues,
                "sortOrder" to sortOrder.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateStudent(
        userId: String,
        batchId: String,
        studentId: String,
        name: String,
        qrCode: String = "",
        columnValues: Map<String, String>
    ): Result<Unit> {
        val trimmedName = name.trim()
        val trimmedQr = qrCode.trim().take(120)
        val sanitizedValues = sanitizeColumnValues(columnValues)
        val docPath = "users/$userId/batches/$batchId/students/$studentId"
        return try {
            require(batchId.isNotBlank() && studentId.isNotBlank()) { "IDs must not be blank" }
            require(trimmedName.length in 1..80) { "Student name must be 1 to 80 characters" }
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("batches").document(batchId)
                .collection("students").document(studentId)
                .update(
                    mapOf(
                        "name" to trimmedName,
                        "qrCode" to trimmedQr,
                        "columnValues" to sanitizedValues,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(userId: String, batchId: String, studentId: String): Result<Unit> {
        val docPath = "users/$userId/batches/$batchId/students/$studentId"
        return try {
            require(batchId.isNotBlank() && studentId.isNotBlank()) { "IDs must not be blank" }
            val uid = requireUserId(userId)
            db.collection("users").document(uid)
                .collection("batches").document(batchId)
                .collection("students").document(studentId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeMonthAttendance(
        userId: String,
        batchId: String,
        monthKey: String
    ): Flow<List<AttendanceRecord>> = flow {
        val uid = requireUserId(userId)
        require(batchId.isNotBlank()) { "Batch ID must not be blank" }
        require(monthKey.matches(Regex("^[0-9]{4}-[0-9]{2}$"))) { "Invalid month key" }
        val path = "users/$uid/batches/$batchId/attendance"
        emitAll(
            db.collection("users").document(uid)
                .collection("batches").document(batchId)
                .collection("attendance")
                .whereEqualTo("monthKey", monthKey)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun setAttendanceDay(
        userId: String,
        batchId: String,
        studentId: String,
        monthKey: String,
        day: Int,
        markPresent: Boolean,
        existingRecord: AttendanceRecord?,
        allowLockedOverride: Boolean = false
    ): Result<Unit> {
        val recordId = "${monthKey}_${studentId}"
        val docPath = "users/$userId/batches/$batchId/attendance/$recordId"
        return try {
            require(batchId.isNotBlank() && studentId.isNotBlank()) { "IDs must not be blank" }
            require(day in 1..31) { "Day must be 1..31" }
            require(monthKey.matches(Regex("^[0-9]{4}-[0-9]{2}$"))) { "Invalid monthKey" }
            val uid = requireUserId(userId)

            val docRef = db.collection("users").document(uid)
                .collection("batches").document(batchId)
                .collection("attendance").document(recordId)

            mutexFor(docPath).withLock {
                val resolvedRecord = resolveExistingRecord(docRef) ?: existingRecord
                val dayLong = day.toLong()
                if (!allowLockedOverride && resolvedRecord?.lockedDays?.contains(dayLong) == true) {
                    return@withLock
                }
                if (resolvedRecord == null) {
                    if (!markPresent) return@withLock
                    val payload = mapOf(
                        "userId" to uid,
                        "batchId" to batchId,
                        "studentId" to studentId,
                        "monthKey" to monthKey,
                        "presentDays" to listOf(dayLong),
                        "lockedDays" to emptyList<Long>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).await()
                } else {
                    val presentOp = if (markPresent) {
                        FieldValue.arrayUnion(dayLong)
                    } else {
                        FieldValue.arrayRemove(dayLong)
                    }
                    try {
                        docRef.update(
                            mapOf(
                                "presentDays" to presentOp,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } catch (e: FirebaseFirestoreException) {
                        if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                            val nextDays = if (markPresent) {
                                (resolvedRecord.presentDays + dayLong).distinct().sorted().take(31)
                            } else {
                                resolvedRecord.presentDays.filter { it != dayLong }.distinct().sorted()
                            }
                            val payload = mapOf(
                                "userId" to uid,
                                "batchId" to batchId,
                                "studentId" to studentId,
                                "monthKey" to monthKey,
                                "presentDays" to nextDays,
                                "lockedDays" to resolvedRecord.lockedDays.distinct().sorted().take(31),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            docRef.set(payload).await()
                        } else {
                            throw e
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setAttendanceDayLock(
        userId: String,
        batchId: String,
        studentId: String,
        monthKey: String,
        day: Int,
        lock: Boolean,
        existingRecord: AttendanceRecord?
    ): Result<Unit> {
        val recordId = "${monthKey}_${studentId}"
        val docPath = "users/$userId/batches/$batchId/attendance/$recordId"
        return try {
            require(batchId.isNotBlank() && studentId.isNotBlank()) { "IDs must not be blank" }
            require(day in 1..31) { "Day must be 1..31" }
            require(monthKey.matches(Regex("^[0-9]{4}-[0-9]{2}$"))) { "Invalid monthKey" }
            val uid = requireUserId(userId)

            val docRef = db.collection("users").document(uid)
                .collection("batches").document(batchId)
                .collection("attendance").document(recordId)

            mutexFor(docPath).withLock {
                val resolvedRecord = resolveExistingRecord(docRef) ?: existingRecord
                val dayLong = day.toLong()
                if (resolvedRecord == null) {
                    if (!lock) return@withLock
                    val payload = mapOf(
                        "userId" to uid,
                        "batchId" to batchId,
                        "studentId" to studentId,
                        "monthKey" to monthKey,
                        "presentDays" to emptyList<Long>(),
                        "lockedDays" to listOf(dayLong),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).await()
                } else {
                    val lockOp = if (lock) {
                        FieldValue.arrayUnion(dayLong)
                    } else {
                        FieldValue.arrayRemove(dayLong)
                    }
                    try {
                        docRef.update(
                            mapOf(
                                "lockedDays" to lockOp,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } catch (e: FirebaseFirestoreException) {
                        if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                            val nextLocked = if (lock) {
                                (resolvedRecord.lockedDays + dayLong).distinct().sorted().take(31)
                            } else {
                                resolvedRecord.lockedDays.filter { it != dayLong }.distinct().sorted()
                            }
                            val payload = mapOf(
                                "userId" to uid,
                                "batchId" to batchId,
                                "studentId" to studentId,
                                "monthKey" to monthKey,
                                "presentDays" to resolvedRecord.presentDays.distinct().sorted().take(31),
                                "lockedDays" to nextLocked,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            docRef.set(payload).await()
                        } else {
                            throw e
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setAttendanceDayAndLock(
        userId: String,
        batchId: String,
        studentId: String,
        monthKey: String,
        day: Int,
        markPresent: Boolean,
        lock: Boolean,
        existingRecord: AttendanceRecord?
    ): Result<Unit> {
        val recordId = "${monthKey}_${studentId}"
        val docPath = "users/$userId/batches/$batchId/attendance/$recordId"
        return try {
            require(batchId.isNotBlank() && studentId.isNotBlank()) { "IDs must not be blank" }
            require(day in 1..31) { "Day must be 1..31" }
            require(monthKey.matches(Regex("^[0-9]{4}-[0-9]{2}$"))) { "Invalid monthKey" }
            val uid = requireUserId(userId)

            val docRef = db.collection("users").document(uid)
                .collection("batches").document(batchId)
                .collection("attendance").document(recordId)

            mutexFor(docPath).withLock {
                val resolvedRecord = resolveExistingRecord(docRef) ?: existingRecord
                val dayLong = day.toLong()
                if (resolvedRecord == null) {
                    if (!markPresent && !lock) return@withLock
                    val payload = mapOf(
                        "userId" to uid,
                        "batchId" to batchId,
                        "studentId" to studentId,
                        "monthKey" to monthKey,
                        "presentDays" to if (markPresent) listOf(dayLong) else emptyList(),
                        "lockedDays" to if (lock) listOf(dayLong) else emptyList(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).await()
                } else {
                    val presentOp = if (markPresent) {
                        FieldValue.arrayUnion(dayLong)
                    } else {
                        FieldValue.arrayRemove(dayLong)
                    }
                    val lockOp = if (lock) {
                        FieldValue.arrayUnion(dayLong)
                    } else {
                        FieldValue.arrayRemove(dayLong)
                    }
                    try {
                        docRef.update(
                            mapOf(
                                "presentDays" to presentOp,
                                "lockedDays" to lockOp,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    } catch (e: FirebaseFirestoreException) {
                        if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                            val nextPresent = if (markPresent) {
                                (resolvedRecord.presentDays + dayLong).distinct().sorted().take(31)
                            } else {
                                resolvedRecord.presentDays.filter { it != dayLong }.distinct().sorted()
                            }
                            val nextLocked = if (lock) {
                                (resolvedRecord.lockedDays + dayLong).distinct().sorted().take(31)
                            } else {
                                resolvedRecord.lockedDays.filter { it != dayLong }.distinct().sorted()
                            }
                            val payload = mapOf(
                                "userId" to uid,
                                "batchId" to batchId,
                                "studentId" to studentId,
                                "monthKey" to monthKey,
                                "presentDays" to nextPresent,
                                "lockedDays" to nextLocked,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            docRef.set(payload).await()
                        } else {
                            throw e
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markAllStudentsForDay(
        userId: String,
        batchId: String,
        monthKey: String,
        day: Int,
        markPresent: Boolean,
        students: List<Student>,
        recordsByStudentId: Map<String, AttendanceRecord>
    ): Result<Int> {
        val basePath = "users/$userId/batches/$batchId/attendance"
        return try {
            require(batchId.isNotBlank()) { "Batch ID must not be blank" }
            require(day in 1..31) { "Day must be 1..31" }
            require(monthKey.matches(Regex("^[0-9]{4}-[0-9]{2}$"))) { "Invalid monthKey" }
            val uid = requireUserId(userId)
            val dayLong = day.toLong()

            val attendanceCol = db.collection("users").document(uid)
                .collection("batches").document(batchId)
                .collection("attendance")

            // Refresh existing records map to avoid set() on an already-created server doc
            val serverByStudentId = if (students.any { recordsByStudentId[it.id] == null }) {
                attendanceCol.whereEqualTo("monthKey", monthKey).get().await()
                    .toObjects(AttendanceRecord::class.java)
                    .associateBy { it.studentId }
            } else {
                emptyMap()
            }

            var skippedLocked = 0
            val operations = mutableListOf<Pair<Boolean, Pair<String, Map<String, Any>>>>()
            for (student in students) {
                val existing = recordsByStudentId[student.id] ?: serverByStudentId[student.id]
                if (existing?.lockedDays?.contains(dayLong) == true) {
                    skippedLocked++
                    continue
                }
                val recordId = "${monthKey}_${student.id}"
                if (existing == null) {
                    if (markPresent) {
                        val payload = mapOf(
                            "userId" to uid,
                            "batchId" to batchId,
                            "studentId" to student.id,
                            "monthKey" to monthKey,
                            "presentDays" to listOf(dayLong),
                            "lockedDays" to emptyList<Long>(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        operations.add(true to (recordId to payload))
                    }
                } else {
                    val alreadyPresent = existing.presentDays.contains(dayLong)
                    if (alreadyPresent != markPresent) {
                        val nextDays = if (markPresent) {
                            (existing.presentDays + dayLong).distinct().sorted().take(31)
                        } else {
                            existing.presentDays.filter { it != dayLong }.distinct().sorted()
                        }
                        val updateMap = mapOf(
                            "presentDays" to nextDays,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        operations.add(false to (recordId to updateMap))
                    }
                }
            }

            if (operations.isEmpty()) return Result.success(skippedLocked)

            operations.chunked(400).forEach { chunk ->
                val writeBatch = db.batch()
                for ((isCreate, entry) in chunk) {
                    val (recordId, data) = entry
                    val ref = attendanceCol.document(recordId)
                    if (isCreate) {
                        writeBatch.set(ref, data)
                    } else {
                        writeBatch.update(ref, data)
                    }
                }
                writeBatch.commit().await()
            }
            Result.success(skippedLocked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    private suspend fun resolveExistingRecord(
        docRef: DocumentReference
    ): AttendanceRecord? {
        val cached = runCatching {
            docRef.get(Source.CACHE).await()
        }.getOrNull()
        if (cached != null && cached.exists()) {
            return cached.toObject(AttendanceRecord::class.java)
        }
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) snap.toObject(AttendanceRecord::class.java) else null
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                null
            } else {
                throw e
            }
        }
    }

    private fun sanitizeColumns(columns: List<String>): List<String> =
        columns.map { it.trim().take(40) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(12)

    private fun sanitizeColumnValues(values: Map<String, String>): Map<String, String> =
        values.entries
            .mapNotNull { (k, v) ->
                val key = k.trim().take(40)
                val valTrim = v.trim().take(120)
                if (key.isNotBlank() && valTrim.isNotBlank()) key to valTrim else null
            }
            .take(15)
            .toMap()
}
