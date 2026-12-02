package com.example

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.outlined.FactCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AppPreferencesRepository
import com.example.data.AttendancePdfGenerator
import com.example.data.AttendanceRepository
import com.example.model.Batch
import com.example.model.Student
import com.example.model.UiState
import com.example.ui.AttendanceDashboardData
import com.example.ui.AttendanceViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.AddEditStudentDialog
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CreateGroupDialog
import com.example.ui.components.ProfileSideDrawerContent
import com.example.ui.components.TextInputDialog
import com.example.ui.screens.AppInfoScreen
import com.example.ui.screens.ColumnsAndBatchesScreen
import com.example.ui.screens.DailyAttendanceScreen
import com.example.ui.screens.GroupsScreen
import com.example.ui.screens.MonthlySheetScreen
import com.example.ui.screens.QrAttendanceScannerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.HelloEpsTheme
import com.example.ui.theme.HelloEpsWhiteSheetTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_GROUPS = "groups"
const val ROUTE_GROUP_DETAIL = "group_detail"
const val ROUTE_QR_SCANNER = "qr_scanner"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_APP_INFO = "app_info"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HelloEpsTheme(darkTheme = false) {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = auth.currentUser }
        )
    } else {
        key(user.uid) {
            HelloEpsMainShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName,
                userEmail = user.email,
                userPhotoUrl = user.photoUrl?.toString()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HelloEpsMainShell(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    userPhotoUrl: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val viewModel: AttendanceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AttendanceViewModel(
                    repository = AttendanceRepository(db),
                    currentUserId = currentUserId,
                    appPreferences = AppPreferencesRepository(app)
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_GROUPS

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    // Inside Group tab: 0 = Sheet (default), 1 = Daily Roll Call, 2 = Columns & Overview
    var groupTabIndex by remember { mutableIntStateOf(0) }

    // Dialog states
    var showAddStudentDialog by remember { mutableStateOf(false) }
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var deletingStudent by remember { mutableStateOf<Student?>(null) }
    var showAddColumnDialog by remember { mutableStateOf(false) }
    var renamingColumn by remember { mutableStateOf<String?>(null) }
    var deletingColumn by remember { mutableStateOf<String?>(null) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var renamingGroup by remember { mutableStateOf<Batch?>(null) }
    var deletingGroup by remember { mutableStateOf<Batch?>(null) }
    var showConfirmClearDay by remember { mutableStateOf(false) }
    var qrPrefillForNewStudent by remember { mutableStateOf("") }
    var pendingPdfBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isExportingPdf by remember { mutableStateOf(false) }

    val openPdfUri: (android.net.Uri) -> Unit = { uri ->
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(viewIntent, "Open Attendance PDF"))
        } catch (_: Exception) {
            scope.launch {
                snackbarHostState.showSnackbar("PDF saved. Install a PDF viewer app to open it.")
            }
        }
    }

    val pdfSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val bytes = pendingPdfBytes
        pendingPdfBytes = null
        if (uri != null && bytes != null) {
            scope.launch {
                AttendancePdfGenerator.writePdfToUri(context, uri, bytes)
                    .onSuccess {
                        val res = snackbarHostState.showSnackbar(
                            message = "Attendance PDF saved",
                            actionLabel = "Open"
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            openPdfUri(uri)
                        }
                    }
                    .onFailure { err ->
                        snackbarHostState.showSnackbar(err.localizedMessage ?: "Failed to save PDF")
                    }
            }
        }
    }

    val successData: AttendanceDashboardData? = (uiState as? UiState.Success)?.data

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = currentRoute == ROUTE_GROUPS,
        drawerContent = {
            ProfileSideDrawerContent(
                userDisplayName = userDisplayName,
                userEmail = userEmail,
                userPhotoUrl = userPhotoUrl,
                settings = settings,
                groupCount = successData?.batches?.size ?: 0,
                activeGroupName = successData?.activeBatch?.name,
                activeStudentCount = successData?.students?.size ?: 0,
                workingDaysCount = successData?.monthInfo?.workingDaysCount() ?: 0,
                currentRoute = currentRoute,
                routeGroups = ROUTE_GROUPS,
                routeSettings = ROUTE_SETTINGS,
                routeInfo = ROUTE_APP_INFO,
                onNavigateGroups = {
                    scope.launch { drawerState.close() }
                    navController.popBackStack(ROUTE_GROUPS, inclusive = false)
                },
                onNavigateSettings = {
                    scope.launch { drawerState.close() }
                    if (currentRoute != ROUTE_SETTINGS) {
                        navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true }
                    }
                },
                onNavigateInfo = {
                    scope.launch { drawerState.close() }
                    if (currentRoute != ROUTE_APP_INFO) {
                        navController.navigate(ROUTE_APP_INFO) { launchSingleTop = true }
                    }
                },
                onCreateGroupClick = {
                    scope.launch { drawerState.close() }
                    showCreateGroupDialog = true
                },
                onAddStudentClick = {
                    scope.launch { drawerState.close() }
                    if (successData?.activeBatch != null) {
                        showAddStudentDialog = true
                    }
                },
                onScanQrClick = {
                    scope.launch { drawerState.close() }
                    if (successData?.activeBatch != null) {
                        navController.navigate(ROUTE_QR_SCANNER) { launchSingleTop = true }
                    }
                },
                onSignOutClick = {
                    scope.launch { drawerState.close() }
                    signOutUser(CredentialManager.create(context), scope)
                }
            )
        }
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                if (currentRoute == ROUTE_GROUP_DETAIL && uiState is UiState.Success) {
                    val activeGroup = (uiState as UiState.Success).data.activeBatch
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = activeGroup?.name ?: "Group Sheet",
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${activeGroup?.customColumns?.size ?: 0} custom columns",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    if (navController.previousBackStackEntry != null) {
                                        navController.popBackStack()
                                    }
                                },
                                modifier = Modifier.testTag("back_to_groups_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Groups"
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { navController.navigate(ROUTE_QR_SCANNER) { launchSingleTop = true } },
                                modifier = Modifier.testTag("topbar_scan_qr_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = "Scan Student QR",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { navController.navigate(ROUTE_SETTINGS) { launchSingleTop = true } },
                                modifier = Modifier.testTag("topbar_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
            } else if (currentRoute == ROUTE_QR_SCANNER && uiState is UiState.Success) {
                val activeGroup = (uiState as UiState.Success).data.activeBatch
                HelloEpsWhiteSheetTheme {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = "QR Attendance Scanner",
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeGroup?.name ?: "Group",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    if (navController.previousBackStackEntry != null) {
                                        navController.popBackStack()
                                    }
                                },
                                modifier = Modifier.testTag("back_from_qr_scanner_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Group"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            } else if (currentRoute == ROUTE_SETTINGS) {
                HelloEpsWhiteSheetTheme {
                    TopAppBar(
                        title = {
                            Text(
                                text = "Settings",
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    if (navController.previousBackStackEntry != null) {
                                        navController.popBackStack()
                                    }
                                },
                                modifier = Modifier.testTag("back_from_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            } else if (currentRoute == ROUTE_APP_INFO) {
                HelloEpsWhiteSheetTheme {
                    TopAppBar(
                        title = {
                            Text(
                                text = "App Information",
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = {
                                    if (navController.previousBackStackEntry != null) {
                                        navController.popBackStack()
                                    }
                                },
                                modifier = Modifier.testTag("back_from_info_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back to Home"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }
            }
        },
        bottomBar = {
            if (currentRoute == ROUTE_GROUP_DETAIL && uiState is UiState.Success) {
                NavigationBar {
                    NavigationBarItem(
                        selected = groupTabIndex == 0,
                        onClick = { groupTabIndex = 0 },
                        icon = {
                            Icon(
                                imageVector = if (groupTabIndex == 0) Icons.Filled.TableChart else Icons.Outlined.TableChart,
                                contentDescription = "Sheet"
                            )
                        },
                        label = { Text("Sheet", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("tab_sheet")
                    )
                    NavigationBarItem(
                        selected = groupTabIndex == 1,
                        onClick = { groupTabIndex = 1 },
                        icon = {
                            Icon(
                                imageVector = if (groupTabIndex == 1) Icons.AutoMirrored.Filled.FactCheck else Icons.AutoMirrored.Outlined.FactCheck,
                                contentDescription = "Daily"
                            )
                        },
                        label = { Text("Daily", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("tab_daily")
                    )
                    NavigationBarItem(
                        selected = groupTabIndex == 2,
                        onClick = { groupTabIndex = 2 },
                        icon = {
                            Icon(
                                imageVector = if (groupTabIndex == 2) Icons.Filled.ViewColumn else Icons.Outlined.ViewColumn,
                                contentDescription = "Columns"
                            )
                        },
                        label = { Text("Columns", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("tab_columns")
                    )
                }
            }
        },
        floatingActionButton = {
            if (currentRoute == ROUTE_GROUPS && uiState is UiState.Success) {
                HelloEpsWhiteSheetTheme {
                    ExtendedFloatingActionButton(
                        onClick = { showCreateGroupDialog = true },
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text("Create Group", fontWeight = FontWeight.ExtraBold) },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                        modifier = Modifier.testTag("fab_create_group")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val state = uiState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Text(
                                text = "Loading Hello E-Attendance groups...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    }
                }

                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Unable to sync register",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
                            )
                            Button(onClick = { signOutUser(CredentialManager.create(context), scope) }) {
                                Text("Switch Account")
                            }
                        }
                    }
                }

                is UiState.Success -> {
                    val dashboardData = state.data

                    LaunchedEffect(currentRoute, dashboardData.batches.size) {
                        if ((currentRoute == ROUTE_GROUP_DETAIL || currentRoute == ROUTE_QR_SCANNER) && dashboardData.batches.isEmpty()) {
                            navController.popBackStack(ROUTE_GROUPS, inclusive = false)
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_GROUPS,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(ROUTE_GROUPS) {
                            GroupsScreen(
                                batches = dashboardData.batches,
                                monthInfo = dashboardData.monthInfo,
                                userEmail = userEmail,
                                userDisplayName = userDisplayName,
                                userPhotoUrl = userPhotoUrl,
                                saturdayHolidayEnabled = settings.saturdayHolidayEnabled,
                                onOpenGroup = { group ->
                                    viewModel.selectBatch(group.id)
                                    groupTabIndex = 0
                                    navController.navigate(ROUTE_GROUP_DETAIL) { launchSingleTop = true }
                                },
                                onCreateGroupClick = { showCreateGroupDialog = true },
                                onRenameGroupClick = { renamingGroup = it },
                                onDeleteGroupClick = { deletingGroup = it },
                                onOpenProfileDrawer = { scope.launch { drawerState.open() } }
                            )
                        }

                        composable(ROUTE_SETTINGS) {
                            SettingsScreen(
                                userDisplayName = userDisplayName,
                                userEmail = userEmail,
                                userPhotoUrl = userPhotoUrl,
                                settings = settings,
                                activeGroupName = dashboardData.activeBatch?.name,
                                onSaveProfileLabels = viewModel::updateProfileLabels,
                                onToggleSaturdayHoliday = viewModel::setSaturdayHolidayEnabled,
                                onToggleAutoGenerateId = viewModel::setAutoGenerateStudentId,
                                onToggleShowQrBadges = viewModel::setShowQrBadgesInDailyList,
                                onToggleScannerHaptic = viewModel::setScannerHapticEnabled,
                                onCreateGroupClick = { showCreateGroupDialog = true },
                                onAddStudentClick = { showAddStudentDialog = true },
                                onOpenInfoClick = { navController.navigate(ROUTE_APP_INFO) { launchSingleTop = true } },
                                onSignOutClick = { signOutUser(CredentialManager.create(context), scope) }
                            )
                        }

                        composable(ROUTE_APP_INFO) {
                            AppInfoScreen()
                        }

                        composable(ROUTE_GROUP_DETAIL) {
                            BackHandler(enabled = groupTabIndex != 0) {
                                groupTabIndex = 0
                            }
                            when (groupTabIndex) {
                                0 -> MonthlySheetScreen(
                                    data = dashboardData,
                                    onSelectMonthDelta = viewModel::selectMonthDelta,
                                    onJumpToCurrentMonth = viewModel::jumpToCurrentMonth,
                                    onTogglePresent = viewModel::toggleStudentAttendance,
                                    onSetAttendanceForced = viewModel::setAttendanceFromLockedOption,
                                    onToggleLock = viewModel::toggleAttendanceLock,
                                    onUnlockOnly = viewModel::unlockAttendanceCell,
                                    onMarkAllForDay = viewModel::markAllForDay,
                                    onEditStudentClick = { editingStudent = it },
                                    onAddStudentClick = { showAddStudentDialog = true },
                                    onAddColumnClick = { showAddColumnDialog = true },
                                    onRenameColumnClick = { renamingColumn = it },
                                    onRemoveColumnClick = { deletingColumn = it },
                                    onShareCsvClick = {
                                        val csv = viewModel.buildMonthlyCsvReport()
                                        if (csv.isNotBlank()) {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_SUBJECT,
                                                    "Hello E-Attendance - ${dashboardData.activeBatch?.name ?: ""} - ${dashboardData.monthInfo.displayTitle}"
                                                )
                                                putExtra(Intent.EXTRA_TEXT, csv)
                                            }
                                            try {
                                                context.startActivity(
                                                    Intent.createChooser(shareIntent, "Share Attendance CSV")
                                                )
                                            } catch (_: Exception) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("No app available to share CSV report")
                                                }
                                            }
                                        }
                                    },
                                    onDownloadPdfClick = {
                                        if (isExportingPdf) return@MonthlySheetScreen
                                        isExportingPdf = true
                                        scope.launch {
                                            try {
                                                val pdfBytes = AttendancePdfGenerator.generatePdfBytes(dashboardData)
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                    AttendancePdfGenerator.savePdfToDownloads(
                                                        context = context,
                                                        data = dashboardData,
                                                        pdfBytes = pdfBytes
                                                    ).onSuccess { result ->
                                                        val res = snackbarHostState.showSnackbar(
                                                            message = "Saved ${result.fileName} to Downloads",
                                                            actionLabel = "Open"
                                                        )
                                                        if (res == SnackbarResult.ActionPerformed) {
                                                            openPdfUri(result.uri)
                                                        }
                                                    }.onFailure {
                                                        pendingPdfBytes = pdfBytes
                                                        pdfSaveLauncher.launch(
                                                            AttendancePdfGenerator.buildSuggestedFileName(dashboardData)
                                                        )
                                                    }
                                                } else {
                                                    pendingPdfBytes = pdfBytes
                                                    pdfSaveLauncher.launch(
                                                        AttendancePdfGenerator.buildSuggestedFileName(dashboardData)
                                                    )
                                                }
                                            } catch (e: Exception) {
                                                snackbarHostState.showSnackbar(
                                                    e.localizedMessage ?: "Failed to generate PDF"
                                                )
                                            } finally {
                                                isExportingPdf = false
                                            }
                                        }
                                    },
                                    onScanQrClick = { navController.navigate(ROUTE_QR_SCANNER) { launchSingleTop = true } }
                                )

                                1 -> DailyAttendanceScreen(
                                    data = dashboardData,
                                    onSelectMonthDelta = viewModel::selectMonthDelta,
                                    onJumpToCurrentMonth = viewModel::jumpToCurrentMonth,
                                    onSelectDay = viewModel::selectDay,
                                    onSelectBatch = viewModel::selectBatch,
                                    onOpenNewBatchDialog = { showCreateGroupDialog = true },
                                    onSearchQueryChange = viewModel::updateSearchQuery,
                                    onTogglePresent = viewModel::toggleStudentAttendance,
                                    onSetAttendanceForced = viewModel::setAttendanceFromLockedOption,
                                    onToggleLock = viewModel::toggleAttendanceLock,
                                    onUnlockOnly = viewModel::unlockAttendanceCell,
                                    onMarkAllPresent = { viewModel.markAllForSelectedDay(true) },
                                    onClearAllDay = { showConfirmClearDay = true },
                                    onAddStudentClick = { showAddStudentDialog = true },
                                    onEditStudentClick = { editingStudent = it },
                                    onScanQrClick = { navController.navigate(ROUTE_QR_SCANNER) { launchSingleTop = true } },
                                    onGenerateMissingQrIdsClick = viewModel::generateMissingStudentQrIds,
                                    showQrBadges = settings.showQrBadgesInDailyList
                                )

                                else -> ColumnsAndBatchesScreen(
                                    data = dashboardData,
                                    userEmail = userEmail,
                                    onAddColumnClick = { showAddColumnDialog = true },
                                    onQuickAddColumn = viewModel::addCustomColumn,
                                    onRenameColumnClick = { renamingColumn = it },
                                    onRemoveColumnClick = { deletingColumn = it },
                                    onSelectBatch = viewModel::selectBatch,
                                    onCreateBatchClick = { showCreateGroupDialog = true },
                                    onRenameBatchClick = { renamingGroup = it },
                                    onDeleteBatchClick = { deletingGroup = it },
                                    onSignOutClick = { signOutUser(CredentialManager.create(context), scope) }
                                )
                            }
                        }

                        composable(ROUTE_QR_SCANNER) {
                            QrAttendanceScannerScreen(
                                data = dashboardData,
                                onSelectDay = viewModel::selectDay,
                                onProcessQrCode = { code, day ->
                                    viewModel.markStudentPresentByQr(code, day)
                                },
                                onAddStudentWithQr = { unknownQr ->
                                    qrPrefillForNewStudent = unknownQr
                                    showAddStudentDialog = true
                                },
                                hapticFeedbackEnabled = settings.scannerHapticEnabled
                            )
                        }
                    }

                    // Dialogs
                    if (showCreateGroupDialog) {
                        CreateGroupDialog(
                            onDismiss = { showCreateGroupDialog = false },
                            onCreate = { groupName, columns ->
                                showCreateGroupDialog = false
                                viewModel.createBatch(
                                    name = groupName,
                                    columns = columns,
                                    onCreated = {
                                        groupTabIndex = 0
                                        if (currentRoute != ROUTE_GROUP_DETAIL) {
                                            navController.navigate(ROUTE_GROUP_DETAIL) { launchSingleTop = true }
                                        }
                                    }
                                )
                            }
                        )
                    }

                    if (showAddStudentDialog) {
                        val existingQrs = remember(dashboardData.students) {
                            dashboardData.students.mapNotNull {
                                it.qrCode.trim().lowercase().takeIf(String::isNotEmpty)
                            }.toSet()
                        }
                        AddEditStudentDialog(
                            initialStudent = null,
                            customColumns = dashboardData.activeBatch?.customColumns.orEmpty(),
                            groupName = dashboardData.activeBatch?.name.orEmpty(),
                            existingQrCodes = existingQrs,
                            initialQrCodePrefill = qrPrefillForNewStudent,
                            autoGenerateQr = settings.autoGenerateStudentId,
                            onDismiss = {
                                showAddStudentDialog = false
                                qrPrefillForNewStudent = ""
                            },
                            onSave = { name, qrCode, values ->
                                viewModel.addStudent(name, qrCode, values)
                                showAddStudentDialog = false
                                qrPrefillForNewStudent = ""
                            },
                            onQuickAddColumn = viewModel::addCustomColumn
                        )
                    }

                    editingStudent?.let { stu ->
                        val otherQrs = remember(dashboardData.students, stu.id) {
                            dashboardData.students.filter { it.id != stu.id }
                                .mapNotNull { it.qrCode.trim().lowercase().takeIf(String::isNotEmpty) }
                                .toSet()
                        }
                        AddEditStudentDialog(
                            initialStudent = stu,
                            customColumns = dashboardData.activeBatch?.customColumns.orEmpty(),
                            groupName = dashboardData.activeBatch?.name.orEmpty(),
                            existingQrCodes = otherQrs,
                            onDismiss = { editingStudent = null },
                            onSave = { name, qrCode, values ->
                                viewModel.updateStudent(stu.id, name, qrCode, values)
                                editingStudent = null
                            },
                            onQuickAddColumn = viewModel::addCustomColumn,
                            onDelete = {
                                editingStudent = null
                                deletingStudent = stu
                            }
                        )
                    }

                    deletingStudent?.let { stu ->
                        ConfirmActionDialog(
                            title = "Remove Student?",
                            message = "Remove ${stu.name} from ${dashboardData.activeBatch?.name ?: "this group"}?",
                            confirmLabel = "Remove",
                            isDestructive = true,
                            onDismiss = { deletingStudent = null },
                            onConfirm = {
                                viewModel.deleteStudent(stu)
                                deletingStudent = null
                            }
                        )
                    }

                    if (showAddColumnDialog) {
                        TextInputDialog(
                            title = "Add Sheet Column",
                            label = "Column Title",
                            placeholder = "e.g., Phone, Shift, Course",
                            confirmLabel = "Add Column",
                            maxLength = 40,
                            onDismiss = { showAddColumnDialog = false },
                            onConfirm = { colName ->
                                viewModel.addCustomColumn(colName)
                                showAddColumnDialog = false
                            }
                        )
                    }

                    renamingColumn?.let { oldCol ->
                        TextInputDialog(
                            title = "Rename Column",
                            label = "Column Title",
                            placeholder = "Column name",
                            initialValue = oldCol,
                            confirmLabel = "Rename",
                            maxLength = 40,
                            onDismiss = { renamingColumn = null },
                            onConfirm = { newCol ->
                                viewModel.renameCustomColumn(oldCol, newCol)
                                renamingColumn = null
                            }
                        )
                    }

                    deletingColumn?.let { col ->
                        ConfirmActionDialog(
                            title = "Remove Column?",
                            message = "Remove \"$col\" from this group's sheet?",
                            confirmLabel = "Remove",
                            isDestructive = true,
                            onDismiss = { deletingColumn = null },
                            onConfirm = {
                                viewModel.removeCustomColumn(col)
                                deletingColumn = null
                            }
                        )
                    }

                    renamingGroup?.let { batch ->
                        TextInputDialog(
                            title = "Rename Group",
                            label = "Group Name",
                            placeholder = "Group name",
                            initialValue = batch.name,
                            confirmLabel = "Save",
                            maxLength = 60,
                            onDismiss = { renamingGroup = null },
                            onConfirm = { newName ->
                                viewModel.renameBatch(batch, newName)
                                renamingGroup = null
                            }
                        )
                    }

                    deletingGroup?.let { batch ->
                        ConfirmActionDialog(
                            title = "Delete Group?",
                            message = "Delete \"${batch.name}\" and remove this group from your register?",
                            confirmLabel = "Delete",
                            isDestructive = true,
                            onDismiss = { deletingGroup = null },
                            onConfirm = {
                                viewModel.deleteBatch(batch)
                                deletingGroup = null
                            }
                        )
                    }

                    if (showConfirmClearDay) {
                        ConfirmActionDialog(
                            title = "Untick All Students?",
                            message = "Mark all students Absent for Day ${dashboardData.selectedDay} of ${dashboardData.monthInfo.displayTitle}?",
                            confirmLabel = "Untick All",
                            isDestructive = true,
                            onDismiss = { showConfirmClearDay = false },
                            onConfirm = {
                                viewModel.markAllForSelectedDay(false)
                                showConfirmClearDay = false
                            }
                        )
                    }
                }
            }
        }
    }
    }
}
