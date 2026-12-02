package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppSettingsState
import com.example.data.AttendancePdfGenerator
import com.example.model.AttendanceRecord
import com.example.model.Batch
import com.example.model.MonthDetector
import com.example.model.Student
import com.example.model.StudentIdGenerator
import com.example.ui.AttendanceDashboardData
import com.example.ui.components.AddEditStudentDialog
import com.example.ui.components.ProfileSideDrawerContent
import com.example.ui.components.QrCodeBitmap
import com.example.ui.screens.AppInfoScreen
import com.example.ui.screens.ColumnsAndBatchesScreen
import com.example.ui.screens.DailyAttendanceScreen
import com.example.ui.screens.GroupsScreen
import com.example.ui.screens.MonthlySheetScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.HelloEpsTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Hello E-Attendance", appName)
  }

  @Test
  fun `month detector sets saturday holiday and accurate working day percent`() {
    val info = MonthDetector.buildMonthInfo(2026, Calendar.DECEMBER)
    assertEquals(31, info.daysInMonth)
    assertTrue(info.days.all { it.dayOfWeekShort.length == 3 })

    // Dec 5, 2026 is Saturday (holiday); Dec 6, 2026 is Sunday (working day)
    val dec5 = info.days[4]
    val dec6 = info.days[5]
    assertEquals("Sat", dec5.dayOfWeekShort)
    assertTrue(dec5.isHoliday)
    assertEquals("Sun", dec6.dayOfWeekShort)
    assertFalse(dec6.isHoliday)

    // 4 Saturdays in Dec 2026 -> 27 working days
    assertEquals(27, info.workingDaysCount())
    assertEquals(0, info.calculateAttendancePercent(0))
    assertEquals(4, info.calculateAttendancePercent(1))
    assertEquals(7, info.calculateAttendancePercent(2))
    assertEquals(52, info.calculateAttendancePercent(14))
    assertEquals(100, info.calculateAttendancePercent(27))
  }

  private fun sampleData(): AttendanceDashboardData {
    val batch = Batch(id = "b1", userId = "u1", name = "EPS Morning", customColumns = listOf("Phone", "Shift"))
    val student = Student(
      id = "s1",
      userId = "u1",
      batchId = "b1",
      name = "Aarav Shrestha",
      qrCode = "EPS-101",
      columnValues = mapOf("Phone" to "9800000001", "Shift" to "Morning"),
      sortOrder = 1L
    )
    val monthInfo = MonthDetector.buildMonthInfo(2026, Calendar.DECEMBER)
    val record = AttendanceRecord(
      id = "${monthInfo.monthKey}_s1",
      userId = "u1",
      batchId = "b1",
      studentId = "s1",
      monthKey = monthInfo.monthKey,
      presentDays = listOf(1L, 2L),
      lockedDays = listOf(2L)
    )
    return AttendanceDashboardData(
      batches = listOf(batch),
      activeBatch = batch,
      monthInfo = monthInfo,
      selectedDay = 2,
      students = listOf(student),
      recordsByStudentId = mapOf("s1" to record)
    )
  }

  @Test
  fun `groups screen renders cleanly with profile drawer trigger and no duplicate home buttons`() {
    val data = sampleData()
    var drawerOpened = false
    composeTestRule.setContent {
      HelloEpsTheme {
        GroupsScreen(
          batches = data.batches,
          monthInfo = data.monthInfo,
          userEmail = "teacher@helloeps.edu",
          onOpenGroup = {},
          onCreateGroupClick = {},
          onRenameGroupClick = {},
          onDeleteGroupClick = {},
          onOpenProfileDrawer = { drawerOpened = true }
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("HELLO E-ATTENDANCE").assertExists()
    composeTestRule.onNodeWithText("EPS Morning").assertExists()
    composeTestRule.onNodeWithText("Sat Holiday").assertExists()
    composeTestRule.onNodeWithTag("delete_group_b1").assertExists()
    composeTestRule.onNodeWithTag("home_info_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("home_settings_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("home_add_group_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("home_profile_menu_button").assertExists().performClick()
    composeTestRule.waitForIdle()
    assertTrue(drawerOpened)
  }

  @Test
  fun `monthly sheet screen renders holiday badge and percentage cleanly`() {
    val data = sampleData()
    composeTestRule.setContent {
      HelloEpsTheme {
        MonthlySheetScreen(
          data = data,
          onSelectMonthDelta = {},
          onJumpToCurrentMonth = {},
          onTogglePresent = { _, _, _ -> },
          onSetAttendanceForced = { _, _, _ -> },
          onToggleLock = { _, _ -> },
          onUnlockOnly = { _, _ -> },
          onMarkAllForDay = { _, _ -> },
          onEditStudentClick = {},
          onAddStudentClick = {},
          onAddColumnClick = {},
          onRenameColumnClick = {},
          onRemoveColumnClick = {},
          onShareCsvClick = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("ATTENDANCE CONTROL").assertExists()
    composeTestRule.onNodeWithText("SAT = HOLIDAY").assertExists()
    composeTestRule.onNodeWithText("Aarav Shrestha").assertExists()
    composeTestRule.onNodeWithText("ID: EPS-101").assertExists()
    composeTestRule.onNodeWithText("7%").assertExists()
    composeTestRule.onNodeWithTag("download_pdf_button").assertExists()
    composeTestRule.onNodeWithTag("sheet_scan_qr_button").assertExists()
  }

  @Test
  fun `daily attendance screen renders cleanly`() {
    val data = sampleData()
    composeTestRule.setContent {
      HelloEpsTheme {
        DailyAttendanceScreen(
          data = data,
          onSelectMonthDelta = {},
          onJumpToCurrentMonth = {},
          onSelectDay = {},
          onSelectBatch = {},
          onOpenNewBatchDialog = {},
          onSearchQueryChange = {},
          onTogglePresent = { _, _, _ -> },
          onSetAttendanceForced = { _, _, _ -> },
          onToggleLock = { _, _ -> },
          onUnlockOnly = { _, _ -> },
          onMarkAllPresent = {},
          onClearAllDay = {},
          onAddStudentClick = {},
          onEditStudentClick = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Present").assertExists()
    composeTestRule.onNodeWithTag("daily_scan_qr_button").assertExists()
    composeTestRule.onNode(
      hasScrollToKeyAction() and hasAnyDescendant(hasTestTag("daily_scan_qr_button"))
    ).performScrollToKey("s1")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("student_qr_badge_s1").assertExists()
  }

  @Test
  fun `columns and batches screen renders cleanly`() {
    val data = sampleData()
    composeTestRule.setContent {
      HelloEpsTheme {
        ColumnsAndBatchesScreen(
          data = data,
          userEmail = "teacher@helloeps.edu",
          onAddColumnClick = {},
          onQuickAddColumn = {},
          onRenameColumnClick = {},
          onRemoveColumnClick = {},
          onSelectBatch = {},
          onCreateBatchClick = {},
          onRenameBatchClick = {},
          onDeleteBatchClick = {},
          onSignOutClick = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Student Columns").assertExists()
    composeTestRule.onNodeWithText("Quick Add Column").assertExists()
  }

  @Test
  fun `app info screen renders details and bottom credit footer`() {
    composeTestRule.setContent {
      HelloEpsTheme {
        AppInfoScreen()
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Hello E-Attendance").assertExists()
    composeTestRule.onNodeWithText("App Features").assertExists()
    composeTestRule.onNodeWithText("Auto Student IDs & QR Cards").performScrollTo().assertExists()
    composeTestRule.onNodeWithText("@License: Hello EPS Education Institute").performScrollTo().assertExists()
    composeTestRule.onNodeWithText("Developer: Andy Scope").performScrollTo().assertExists()
  }

  @Test
  fun `pdf export builds sanitized filename and triggers download callback`() {
    val data = sampleData()
    val fileName = AttendancePdfGenerator.buildSuggestedFileName(data)
    assertEquals("Hello_E_Attendance_EPS_Morning_2026-12.pdf", fileName)

    var clicked = false
    composeTestRule.setContent {
      HelloEpsTheme {
        MonthlySheetScreen(
          data = data,
          onSelectMonthDelta = {},
          onJumpToCurrentMonth = {},
          onTogglePresent = { _, _, _ -> },
          onSetAttendanceForced = { _, _, _ -> },
          onToggleLock = { _, _ -> },
          onUnlockOnly = { _, _ -> },
          onMarkAllForDay = { _, _ -> },
          onEditStudentClick = {},
          onAddStudentClick = {},
          onAddColumnClick = {},
          onRenameColumnClick = {},
          onRemoveColumnClick = {},
          onShareCsvClick = {},
          onDownloadPdfClick = { clicked = true }
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("download_pdf_button").performClick()
    assertTrue(clicked)
  }

  @Test
  fun `student qr matching is case insensitive and ignores empty ids`() {
    val student = Student(id = "s1", name = "Aarav", qrCode = "EPS-101")
    assertTrue(student.matchesQrCode("EPS-101"))
    assertTrue(student.matchesQrCode("  eps-101 \n"))
    assertFalse(student.matchesQrCode("EPS-102"))
    assertFalse(student.matchesQrCode("   "))

    val noQrStudent = Student(id = "s2", name = "Sita", qrCode = "   ")
    assertFalse(noQrStudent.matchesQrCode(""))
    assertFalse(noQrStudent.matchesQrCode("EPS-101"))
  }

  @Test
  fun `qr bitmap helper creates bitmap and card png bytes`() {
    assertNull(QrCodeBitmap.generateQrBitmap("   "))
    val bitmap = QrCodeBitmap.generateQrBitmap("EPS-101", sizePx = 128)
    assertNotNull(bitmap)
    assertEquals(128, bitmap?.width)
    assertEquals(128, bitmap?.height)

    val pngBytes = QrCodeBitmap.generateQrCardPngBytes("Aarav Shrestha", "EPS Morning", "EPS-101")
    assertNotNull(pngBytes)
    assertTrue((pngBytes?.size ?: 0) > 200)
  }

  @Test
  fun `student id generator creates collision free sequential group ids`() {
    assertEquals("EPS-101", StudentIdGenerator.generateNextStudentId("EPS Morning", emptyList()))
    assertEquals(
      "EPS-103",
      StudentIdGenerator.generateNextStudentId("EPS Morning", listOf("EPS-101", "eps-102"))
    )
    assertEquals(
      listOf("KOR-102", "KOR-103", "KOR-104"),
      StudentIdGenerator.generateBatchMissingIds("Korean Class", listOf("KOR-101"), 3)
    )
  }

  @Test
  fun `add student dialog auto generates id and qr preview and flags duplicates`() {
    composeTestRule.setContent {
      HelloEpsTheme {
        AddEditStudentDialog(
          initialStudent = null,
          customColumns = emptyList(),
          groupName = "EPS Morning",
          existingQrCodes = setOf("eps-101"),
          onDismiss = {},
          onSave = { _, _, _ -> },
          onQuickAddColumn = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    // Auto-generated next unique ID should be EPS-102 with live QR preview
    composeTestRule.onNodeWithText("ID: EPS-102").assertExists()
    composeTestRule.onNodeWithTag("student_qr_inline_preview").assertExists()

    // Tap regenerate -> increments to EPS-103
    composeTestRule.onNodeWithTag("regenerate_student_qr_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("ID: EPS-103").assertExists()

    // Entering an already assigned ID flags duplicate and disables save
    composeTestRule.onNodeWithTag("student_name_input").performTextInput("Sita Rai")
    composeTestRule.onNodeWithTag("student_qr_input").performTextReplacement("EPS-101")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("This QR ID is already assigned to another student in this group.").assertExists()
    composeTestRule.onNodeWithTag("save_student_button").assertIsNotEnabled()
  }

  @Test
  fun `daily attendance shows auto generate missing ids button when a student lacks id`() {
    val base = sampleData()
    val missingStudent = Student(id = "s2", userId = "u1", batchId = "b1", name = "Sita Rai", qrCode = "")
    val data = base.copy(students = base.students + missingStudent)
    var clicked = false
    composeTestRule.setContent {
      HelloEpsTheme {
        DailyAttendanceScreen(
          data = data,
          onSelectMonthDelta = {},
          onJumpToCurrentMonth = {},
          onSelectDay = {},
          onSelectBatch = {},
          onOpenNewBatchDialog = {},
          onSearchQueryChange = {},
          onTogglePresent = { _, _, _ -> },
          onSetAttendanceForced = { _, _, _ -> },
          onToggleLock = { _, _ -> },
          onUnlockOnly = { _, _ -> },
          onMarkAllPresent = {},
          onClearAllDay = {},
          onAddStudentClick = {},
          onEditStudentClick = {},
          onGenerateMissingQrIdsClick = { clicked = true }
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNode(
      hasScrollToKeyAction() and hasAnyDescendant(hasTestTag("generate_missing_qr_button"))
    ).performScrollToKey("controls")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("generate_missing_qr_button").assertExists().performClick()
    composeTestRule.waitForIdle()
    assertTrue(clicked)
  }

  @Test
  fun `profile side drawer renders educator profile stats quick add and settings`() {
    var addGroupClicked = false
    var settingsClicked = false
    composeTestRule.setContent {
      HelloEpsTheme {
        ProfileSideDrawerContent(
          userDisplayName = "Andy Scope",
          userEmail = "4ndyscope@gmail.com",
          userPhotoUrl = null,
          settings = AppSettingsState(),
          groupCount = 2,
          activeGroupName = "EPS Morning",
          activeStudentCount = 15,
          workingDaysCount = 27,
          currentRoute = ROUTE_GROUPS,
          routeGroups = ROUTE_GROUPS,
          routeSettings = ROUTE_SETTINGS,
          routeInfo = ROUTE_APP_INFO,
          onNavigateGroups = {},
          onNavigateSettings = { settingsClicked = true },
          onNavigateInfo = {},
          onCreateGroupClick = { addGroupClicked = true },
          onAddStudentClick = {},
          onScanQrClick = {},
          onSignOutClick = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profile_side_drawer").assertExists()
    composeTestRule.onNodeWithText("Andy Scope").assertExists()
    composeTestRule.onNodeWithText("4ndyscope@gmail.com").assertExists()
    composeTestRule.onNodeWithTag("drawer_add_group_item").performScrollTo().assertExists().performClick()
    composeTestRule.onNodeWithTag("drawer_add_student_item").performScrollTo().assertExists()
    composeTestRule.onNodeWithTag("drawer_settings_item").performScrollTo().assertExists().performClick()
    composeTestRule.onNodeWithTag("drawer_sign_out_button").assertExists()
    composeTestRule.waitForIdle()
    assertTrue(addGroupClicked)
    assertTrue(settingsClicked)
  }

  @Test
  fun `settings screen renders profile quick add and attendance toggles`() {
    var autoIdToggled = true
    var addGroupClicked = false
    composeTestRule.setContent {
      HelloEpsTheme {
        SettingsScreen(
          userDisplayName = "Andy Scope",
          userEmail = "4ndyscope@gmail.com",
          userPhotoUrl = null,
          settings = AppSettingsState(),
          activeGroupName = "EPS Morning",
          onSaveProfileLabels = { _, _ -> },
          onToggleSaturdayHoliday = {},
          onToggleAutoGenerateId = { autoIdToggled = it },
          onToggleShowQrBadges = {},
          onToggleScannerHaptic = {},
          onCreateGroupClick = { addGroupClicked = true },
          onAddStudentClick = {},
          onOpenInfoClick = {},
          onSignOutClick = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_save_profile_button").performScrollTo().assertExists()
    composeTestRule.onNode(hasScrollToKeyAction()).performScrollToKey("quick_add_card")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_add_group_button").assertExists().performClick()
    composeTestRule.onNodeWithTag("settings_add_student_button").assertExists()
    composeTestRule.onNode(hasScrollToKeyAction()).performScrollToKey("preferences_card")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_auto_id_switch").performScrollTo().assertExists().performClick()
    composeTestRule.waitForIdle()
    assertTrue(addGroupClicked)
    assertFalse(autoIdToggled)
  }

  @Test
  fun `month detector honors saturdayHoliday false flag`() {
    val allWorking = MonthDetector.buildMonthInfo(2026, Calendar.DECEMBER, saturdayHoliday = false)
    assertEquals(31, allWorking.workingDaysCount())
    assertFalse(allWorking.days[4].isHoliday)
  }

  @Test
  fun `monthly sheet displays sat equals working pill when saturday holiday disabled`() {
    val base = sampleData()
    val workingMonth = MonthDetector.buildMonthInfo(2026, Calendar.DECEMBER, saturdayHoliday = false)
    val data = base.copy(monthInfo = workingMonth)
    composeTestRule.setContent {
      HelloEpsTheme {
        MonthlySheetScreen(
          data = data,
          onSelectMonthDelta = {},
          onJumpToCurrentMonth = {},
          onTogglePresent = { _, _, _ -> },
          onSetAttendanceForced = { _, _, _ -> },
          onToggleLock = { _, _ -> },
          onUnlockOnly = { _, _ -> },
          onMarkAllForDay = { _, _ -> },
          onEditStudentClick = {},
          onAddStudentClick = {},
          onAddColumnClick = {},
          onRenameColumnClick = {},
          onRemoveColumnClick = {},
          onShareCsvClick = {}
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("SAT = WORKING").assertExists()
  }
}
