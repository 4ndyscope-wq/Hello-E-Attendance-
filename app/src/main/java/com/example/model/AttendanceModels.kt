package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface QrScanOutcome {
    data class MarkedPresent(val student: Student, val day: Int) : QrScanOutcome
    data class AlreadyPresent(val student: Student, val day: Int) : QrScanOutcome
    data class NotFound(val scannedCode: String) : QrScanOutcome
    data class Error(val message: String) : QrScanOutcome
}

@Keep
@IgnoreExtraProperties
data class Batch(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val customColumns: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val userId: String = "",
    val batchId: String = "",
    val name: String = "",
    val qrCode: String = "",
    val columnValues: Map<String, String> = emptyMap(),
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun matchesQrCode(rawCode: String): Boolean {
        val own = qrCode.trim()
        val target = rawCode.trim()
        return own.isNotEmpty() && own.equals(target, ignoreCase = true)
    }
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val batchId: String = "",
    val studentId: String = "",
    val monthKey: String = "",
    val presentDays: List<Long> = emptyList(),
    val lockedDays: List<Long> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class DayMeta(
    val day: Int,
    val dayOfWeekShort: String,
    val isHoliday: Boolean,
    val isToday: Boolean,
    val isFuture: Boolean
)

data class MonthInfo(
    val year: Int,
    val monthZeroBased: Int, // Calendar.JANUARY .. Calendar.DECEMBER
    val monthKey: String,    // YYYY-MM
    val displayTitle: String, // e.g., "November 2026"
    val shortTitle: String,   // e.g., "Nov 2026"
    val daysInMonth: Int,
    val isCurrentMonth: Boolean,
    val todayDayOfMonth: Int,
    val days: List<DayMeta>,
    val saturdayHolidayEnabled: Boolean = true
) {
    fun workingDaysCount(): Int = days.count { !it.isHoliday }.coerceAtLeast(1)

    fun calculateAttendancePercent(presentCount: Int): Int {
        if (presentCount <= 0) return 0
        val denom = workingDaysCount()
        return ((presentCount.toFloat() / denom.toFloat()) * 100f)
            .roundToInt()
            .coerceIn(0, 100)
    }
}

object MonthDetector {

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun currentDayOfMonth(): Int = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)

    fun buildMonthInfo(
        year: Int,
        monthZeroBased: Int,
        saturdayHoliday: Boolean = true
    ): MonthInfo {
        val now = Calendar.getInstance()
        val nowYear = now.get(Calendar.YEAR)
        val nowMonth = now.get(Calendar.MONTH)
        val nowDay = now.get(Calendar.DAY_OF_MONTH)
        val isCurrentMonth = (year == nowYear && monthZeroBased == nowMonth)

        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }

        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val monthNumber = monthZeroBased + 1
        val monthKey = String.format(Locale.US, "%04d-%02d", year, monthNumber)

        val displayTitle = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
        val shortTitle = SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(cal.time)
        val dowFormatter = SimpleDateFormat("EEE", Locale.US)

        val days = (1..daysInMonth).map { day ->
            cal.set(Calendar.DAY_OF_MONTH, day)
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            val isFuture = when {
                year > nowYear -> true
                year < nowYear -> false
                monthZeroBased > nowMonth -> true
                monthZeroBased < nowMonth -> false
                else -> day > nowDay
            }
            DayMeta(
                day = day,
                dayOfWeekShort = dowFormatter.format(cal.time).take(3),
                isHoliday = saturdayHoliday && dow == Calendar.SATURDAY,
                isToday = isCurrentMonth && day == nowDay,
                isFuture = isFuture
            )
        }

        return MonthInfo(
            year = year,
            monthZeroBased = monthZeroBased,
            monthKey = monthKey,
            displayTitle = displayTitle,
            shortTitle = shortTitle,
            daysInMonth = daysInMonth,
            isCurrentMonth = isCurrentMonth,
            todayDayOfMonth = if (isCurrentMonth) nowDay else 1,
            days = days,
            saturdayHolidayEnabled = saturdayHoliday
        )
    }

    fun shiftMonth(year: Int, monthZeroBased: Int, deltaMonths: Int): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, deltaMonths)
        }
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }
}

object StudentIdGenerator {

    fun deriveGroupPrefix(groupName: String): String {
        val firstToken = groupName.trim()
            .split(Regex("\\s+"))
            .firstOrNull { token -> token.any { it.isLetterOrDigit() && it.code < 128 } }
            .orEmpty()
        val asciiLetters = firstToken
            .filter { it.isLetterOrDigit() && it.code < 128 }
            .uppercase(Locale.US)
            .take(3)
        if (asciiLetters.length >= 2) return asciiLetters

        val anyAscii = groupName
            .filter { it.isLetter() && it.code < 128 }
            .uppercase(Locale.US)
            .take(3)
        return if (anyAscii.length >= 2) anyAscii else "STU"
    }

    fun generateNextStudentId(
        groupName: String,
        existingQrCodes: Collection<String>,
        offset: Int = 0
    ): String {
        val prefix = deriveGroupPrefix(groupName)
        val normalizedExisting = existingQrCodes
            .map { it.trim().lowercase(Locale.US) }
            .filter { it.isNotEmpty() }
            .toHashSet()

        val prefixNumberRegex = Regex("^${Regex.escape(prefix)}-(\\d+)$", RegexOption.IGNORE_CASE)
        val anyTrailingNumberRegex = Regex("-(\\d+)$")

        val maxPrefixNum = existingQrCodes.mapNotNull { code ->
            prefixNumberRegex.find(code.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
        }.maxOrNull()

        val maxAnyNum = maxPrefixNum ?: existingQrCodes.mapNotNull { code ->
            anyTrailingNumberRegex.find(code.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
        }.maxOrNull()

        var nextNum = maxOf(101, (maxAnyNum ?: 100) + 1) + offset.coerceAtLeast(0)
        var candidate = formatId(prefix, nextNum)
        while (normalizedExisting.contains(candidate.lowercase(Locale.US))) {
            nextNum++
            candidate = formatId(prefix, nextNum)
        }
        return candidate
    }

    fun generateBatchMissingIds(
        groupName: String,
        existingQrCodes: Collection<String>,
        count: Int
    ): List<String> {
        if (count <= 0) return emptyList()
        val allocated = existingQrCodes.toMutableList()
        val result = ArrayList<String>(count)
        repeat(count) {
            val nextId = generateNextStudentId(groupName, allocated)
            result.add(nextId)
            allocated.add(nextId)
        }
        return result
    }

    private fun formatId(prefix: String, number: Int): String =
        String.format(Locale.US, "%s-%03d", prefix, number)
}

