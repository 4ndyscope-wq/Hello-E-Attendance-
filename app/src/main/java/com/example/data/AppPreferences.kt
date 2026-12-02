package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "hello_e_attendance_settings"
)

data class AppSettingsState(
    val instituteName: String = "Hello EPS Education Institute",
    val teacherRoleLabel: String = "Educator · Attendance Admin",
    val saturdayHolidayEnabled: Boolean = true,
    val autoGenerateStudentId: Boolean = true,
    val showQrBadgesInDailyList: Boolean = true,
    val scannerHapticEnabled: Boolean = true
)

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val INSTITUTE_NAME = stringPreferencesKey("institute_name")
        val TEACHER_ROLE = stringPreferencesKey("teacher_role")
        val SATURDAY_HOLIDAY = booleanPreferencesKey("saturday_holiday_enabled")
        val AUTO_GENERATE_ID = booleanPreferencesKey("auto_generate_student_id")
        val SHOW_QR_BADGES = booleanPreferencesKey("show_qr_badges_in_daily_list")
        val SCANNER_HAPTIC = booleanPreferencesKey("scanner_haptic_enabled")
    }

    val settingsFlow: Flow<AppSettingsState> = context.appDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AppSettingsState(
                instituteName = prefs[Keys.INSTITUTE_NAME]?.takeIf { it.isNotBlank() }
                    ?: "Hello EPS Education Institute",
                teacherRoleLabel = prefs[Keys.TEACHER_ROLE]?.takeIf { it.isNotBlank() }
                    ?: "Educator · Attendance Admin",
                saturdayHolidayEnabled = prefs[Keys.SATURDAY_HOLIDAY] ?: true,
                autoGenerateStudentId = prefs[Keys.AUTO_GENERATE_ID] ?: true,
                showQrBadgesInDailyList = prefs[Keys.SHOW_QR_BADGES] ?: true,
                scannerHapticEnabled = prefs[Keys.SCANNER_HAPTIC] ?: true
            )
        }

    suspend fun updateProfileLabels(instituteName: String, roleLabel: String) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.INSTITUTE_NAME] = instituteName.trim().take(80)
                .ifEmpty { "Hello EPS Education Institute" }
            prefs[Keys.TEACHER_ROLE] = roleLabel.trim().take(60)
                .ifEmpty { "Educator · Attendance Admin" }
        }
    }

    suspend fun setSaturdayHolidayEnabled(enabled: Boolean) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.SATURDAY_HOLIDAY] = enabled
        }
    }

    suspend fun setAutoGenerateStudentId(enabled: Boolean) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.AUTO_GENERATE_ID] = enabled
        }
    }

    suspend fun setShowQrBadgesInDailyList(enabled: Boolean) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.SHOW_QR_BADGES] = enabled
        }
    }

    suspend fun setScannerHapticEnabled(enabled: Boolean) {
        context.appDataStore.edit { prefs ->
            prefs[Keys.SCANNER_HAPTIC] = enabled
        }
    }
}
