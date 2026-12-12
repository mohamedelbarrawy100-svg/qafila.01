package com.example.ui.navigation

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mosque
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.foundation.layout.fillMaxWidth
import com.example.core.AppSettingsStore
import com.example.core.DoseNotificationHelper
import com.example.core.EmergencyAlarmHelper
import com.example.core.attemptAutoSignIn
import com.example.core.signOut
import com.example.core.switchGoogleAccount
import com.example.model.ReportType
import com.example.model.SupervisorWorkspace
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import com.example.ui.components.FloatingVoiceCommandButton
import com.example.ui.components.GlobalVoiceCommandSheet
import com.example.ui.components.HaramainScreenBackdrop
import com.example.ui.components.PersistentEmergencyTopBanner
import com.example.ui.components.SupervisorEmergencyAlertDialog
import com.example.ui.components.VoiceCommandQuickOverlay
import com.example.ui.components.dialPhone
import com.example.ui.screens.AiCaptureScreen
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CaravanHubScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InstructionsScreen
import com.example.ui.screens.JoinPilgrimScreen
import com.example.ui.screens.LinkingCenterScreen
import com.example.ui.screens.MashaaerMapScreen
import com.example.ui.screens.PharmacyScreen
import com.example.ui.screens.PilgrimDetailScreen
import com.example.ui.screens.PilgrimFormScreen
import com.example.ui.screens.PilgrimPhoneScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.RitualsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SuppliesArchiveScreen
import com.example.viewmodel.AiCommandCallbacks
import com.example.viewmodel.AiTaskState
import com.example.viewmodel.AssistantViewModel
import com.example.viewmodel.QafilahViewModel
import com.example.viewmodel.RoleRoute
import com.example.viewmodel.UiStreamState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private object Routes {
    const val DASHBOARD = "dashboard"
    const val ASSISTANT = "assistant"
    const val CARAVAN = "caravan"
    const val RITUALS = "rituals"
    const val PHARMACY = "pharmacy"
    const val ALERTS = "alerts"
    const val REPORTS = "reports"
    const val INSTRUCTIONS = "instructions"
    const val LINKING = "linking"
    const val JOIN = "join"
    const val PILGRIM_NEW = "pilgrims/new"
    const val PILGRIM_DETAIL = "pilgrims/{pilgrimId}"
    const val PILGRIM_EDIT = "pilgrims/{pilgrimId}/edit"
    const val WATCH_PILGRIM = "watch/{pilgrimId}"
    const val AI_CAPTURE = "ai_capture"
    const val SUPPLIES_ARCHIVE = "supplies_archive"
    const val MASHAAER_MAP = "mashaaer_map"
    const val SETTINGS = "settings"
}

private data class TopTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val SUPERVISOR_TABS = listOf(
    TopTabItem(Routes.DASHBOARD, "الرئيسية", Icons.Default.Home, "tab_dashboard"),
    TopTabItem(Routes.ASSISTANT, "المساعد", Icons.Default.AutoAwesome, "tab_assistant"),
    TopTabItem(Routes.CARAVAN, "القافلة", Icons.Default.Groups, "tab_caravan"),
    TopTabItem(Routes.RITUALS, "المناسك", Icons.Default.Mosque, "tab_rituals"),
    TopTabItem(Routes.REPORTS, "التقارير", Icons.Default.Assessment, "tab_reports")
)

private data class ReportRequest(
    val type: ReportType,
    val pilgrimId: String? = null,
    val groupId: String? = null,
    val filteredPilgrimIds: List<String>? = null,
    val filterSummary: String? = null
)

@Composable
fun AppNavigation(
    pendingNavTarget: String? = null,
    onConsumePendingNavTarget: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            onUnauthenticated = {},
            scope = scope
        )
    }

    if (currentUser == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            AuthenticatedRoot(
                currentUserId = uid,
                pendingNavTarget = pendingNavTarget,
                onConsumePendingNavTarget = onConsumePendingNavTarget,
                onSwitchAccount = { onError ->
                    switchGoogleAccount(
                        context = context,
                        credentialManager = credentialManager,
                        scope = scope,
                        onSwitched = { currentUser = Firebase.auth.currentUser },
                        onError = onError
                    )
                },
                onSignOut = {
                    signOut(credentialManager, scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedRoot(
    currentUserId: String,
    pendingNavTarget: String? = null,
    onConsumePendingNavTarget: () -> Unit = {},
    onSwitchAccount: (onError: (String) -> Unit) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val mainVm: QafilahViewModel = viewModel(
        key = currentUserId,
        factory = QafilahViewModel.provideFactory(context, currentUserId)
    )
    val assistantVm: AssistantViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = AssistantViewModel.Factory
    )

    val roleRoute by mainVm.roleRoute.collectAsStateWithLifecycle()
    val workspaceState by mainVm.workspaceState.collectAsStateWithLifecycle()
    val pilgrimBundleState by mainVm.pilgrimBundleState.collectAsStateWithLifecycle()
    val statusMessage by mainVm.statusMessage.collectAsStateWithLifecycle()
    val isBusy by mainVm.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            mainVm.clearStatusMessage()
        }
    }

    LaunchedEffect(roleRoute) {
        if (roleRoute is RoleRoute.Supervisor) {
            mainVm.ensureProvisioned()
        }
    }

    when (val role = roleRoute) {
        RoleRoute.Loading -> {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background
            ) { padding ->
                HaramainScreenBackdrop(modifier = Modifier.padding(padding)) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text("جاري فتح قافلتك...", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }

        is RoleRoute.Error -> {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background
            ) { padding ->
                HaramainScreenBackdrop(modifier = Modifier.padding(padding)) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(role.message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                            Button(onClick = onSignOut) { Text("تسجيل الخروج") }
                        }
                    }
                }
            }
        }

        is RoleRoute.LinkedPilgrim -> {
            val link = role.link
            var showPilgrimSettings by remember { mutableStateOf(false) }
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background
            ) { padding ->
                HaramainScreenBackdrop(modifier = Modifier.padding(padding)) {
                    if (showPilgrimSettings) {
                        SettingsScreen(
                            isSupervisor = false,
                            isBusy = isBusy,
                            onBack = { showPilgrimSettings = false },
                            onLeavePilgrimMode = {
                                showPilgrimSettings = false
                                mainVm.leavePilgrimMode()
                            },
                            onSwitchAccount = {
                                onSwitchAccount { err -> mainVm.setStatusMessage(err) }
                            },
                            onSignOut = onSignOut,
                            onToast = { mainVm.setStatusMessage(it) }
                        )
                    } else {
                        when (val bs = pilgrimBundleState) {
                            UiStreamState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                                CircularProgressIndicator()
                            }
                            is UiStreamState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(bs.message, color = MaterialTheme.colorScheme.error)
                                    Button(onClick = { mainVm.leavePilgrimMode() }) { Text("الخروج من وضع الحاج") }
                                }
                            }
                            is UiStreamState.Success -> {
                                PilgrimPhoneScreen(
                                    bundle = bs.data,
                                    isBusy = isBusy,
                                    onConfirmDose = { medId, timeLabel ->
                                        mainVm.confirmDose(
                                            supervisorUid = link.supervisorUid,
                                            pilgrimId = link.pilgrimId,
                                            linkedUserId = currentUserId,
                                            medicationId = medId,
                                            timeLabel = timeLabel,
                                            confirmedBy = "pilgrim"
                                        )
                                    },
                                    onUndoDose = { logId ->
                                        mainVm.undoDose(link.supervisorUid, logId)
                                    },
                                    onMarkInstructionRead = { insId ->
                                        mainVm.markInstructionRead(
                                            supervisorUid = link.supervisorUid,
                                            instructionId = insId,
                                            pilgrimId = link.pilgrimId,
                                            linkedUserId = currentUserId
                                        )
                                    },
                                    onSendEmergencyDistress = { reason, onSent ->
                                        mainVm.sendPilgrimEmergencyDistress(
                                            supervisorUid = link.supervisorUid,
                                            pilgrim = bs.data.pilgrim,
                                            groupName = bs.data.groupName,
                                            reason = reason,
                                            onSent = onSent
                                        )
                                    },
                                    onUpdateMyLocation = { zone, lat, lng, note, source ->
                                        mainVm.shareLinkedPilgrimLocation(
                                            supervisorUid = link.supervisorUid,
                                            pilgrimId = link.pilgrimId,
                                            zone = zone,
                                            latitude = lat,
                                            longitude = lng,
                                            note = note,
                                            source = source
                                        )
                                    },
                                    onLeavePilgrimMode = { mainVm.leavePilgrimMode() },
                                    onOpenSettings = { showPilgrimSettings = true },
                                    onSignOut = onSignOut,
                                    onToast = { mainVm.setStatusMessage(it) }
                                )
                            }
                        }
                    }
                }
            }
        }

        RoleRoute.Supervisor -> {
            SupervisorScaffold(
                currentUserId = currentUserId,
                workspaceState = workspaceState,
                isBusy = isBusy,
                snackbarHostState = snackbarHostState,
                mainVm = mainVm,
                assistantVm = assistantVm,
                pendingNavTarget = pendingNavTarget,
                onConsumePendingNavTarget = onConsumePendingNavTarget,
                onSwitchAccount = {
                    onSwitchAccount { err -> mainVm.setStatusMessage(err) }
                },
                onSignOut = onSignOut
            )
        }
    }
}

@Composable
private fun SupervisorScaffold(
    currentUserId: String,
    workspaceState: UiStreamState<SupervisorWorkspace>,
    isBusy: Boolean,
    snackbarHostState: SnackbarHostState,
    mainVm: QafilahViewModel,
    assistantVm: AssistantViewModel,
    pendingNavTarget: String?,
    onConsumePendingNavTarget: () -> Unit,
    onSwitchAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showChrome = currentRoute in SUPERVISOR_TABS.map { it.route }
    val appSettings by AppSettingsStore.settings.collectAsStateWithLifecycle()

    val searchQuery by mainVm.searchQuery.collectAsStateWithLifecycle()
    val pilgrimFilter by mainVm.pilgrimFilter.collectAsStateWithLifecycle()
    val pilgrimSort by mainVm.pilgrimSort.collectAsStateWithLifecycle()

    val aiMessages by assistantVm.messages.collectAsStateWithLifecycle()
    val aiStreaming by assistantVm.isStreaming.collectAsStateWithLifecycle()
    val aiError by assistantVm.chatError.collectAsStateWithLifecycle()
    val aiDraftState by assistantVm.draftState.collectAsStateWithLifecycle()
    val aiCaptureState by assistantVm.aiCaptureState.collectAsStateWithLifecycle()
    val pilgrimBriefs by assistantVm.pilgrimBriefStates.collectAsStateWithLifecycle()
    val voiceOverlayState by assistantVm.voiceOverlayState.collectAsStateWithLifecycle()

    var pendingInstructionDraft by remember { mutableStateOf("") }
    var caravanSubTab by remember { mutableIntStateOf(0) }
    var activeReportRequest by remember { mutableStateOf(ReportRequest(ReportType.CAMPAIGN)) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var aiCaptureMode by remember { mutableStateOf("image") }
    var aiCapturePilgrimId by remember { mutableStateOf("") }
    var suppliesInitialTab by remember { mutableIntStateOf(0) }
    var reportsInitialTab by remember { mutableIntStateOf(0) }
    var reportsOpenedContextually by remember { mutableStateOf(false) }
    var initialMapPilgrimId by remember { mutableStateOf("") }
    var acknowledgedEmergencyIds by remember { mutableStateOf(emptySet<String>()) }
    var alarmedEmergencyIds by remember { mutableStateOf(emptySet<String>()) }
    var forcedOverlayAlertId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            EmergencyAlarmHelper.stopEmergencyFeedback()
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        DoseNotificationHelper.ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !DoseNotificationHelper.hasNotificationPermission(context)
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun navigateTopTab(route: String) {
        if (route == Routes.REPORTS) {
            reportsOpenedContextually = false
            reportsInitialTab = 0
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openReportScreen(
        type: ReportType,
        pilgrimId: String? = null,
        groupId: String? = null,
        filteredIds: List<String>? = null,
        filterSummary: String? = null
    ) {
        activeReportRequest = ReportRequest(
            type = type,
            pilgrimId = pilgrimId,
            groupId = groupId,
            filteredPilgrimIds = filteredIds,
            filterSummary = filterSummary
        )
        reportsOpenedContextually = true
        reportsInitialTab = 1
        navController.navigate(Routes.REPORTS) {
            launchSingleTop = true
        }
    }

    fun openAiCapture(
        mode: String = "image",
        pilgrimId: String = "",
        preserveState: Boolean = false
    ) {
        if (!preserveState) {
            assistantVm.clearAiCaptureState()
        }
        aiCaptureMode = mode
        aiCapturePilgrimId = pilgrimId
        navController.navigate(Routes.AI_CAPTURE) {
            launchSingleTop = true
        }
    }

    fun openSuppliesArchive(tab: Int = 0) {
        suppliesInitialTab = tab.coerceIn(0, 2)
        navController.navigate(Routes.SUPPLIES_ARCHIVE) {
            launchSingleTop = true
        }
    }

    fun handleAiNavigation(target: String) {
        when {
            target == "dashboard" -> navigateTopTab(Routes.DASHBOARD)
            target == "assistant" -> navigateTopTab(Routes.ASSISTANT)
            target == "caravan" || target == "pilgrims" -> {
                caravanSubTab = 0
                navigateTopTab(Routes.CARAVAN)
            }
            target == "groups" -> {
                caravanSubTab = 1
                navigateTopTab(Routes.CARAVAN)
            }
            target == "trip" -> {
                caravanSubTab = 2
                navigateTopTab(Routes.CARAVAN)
            }
            target == "rituals" -> navigateTopTab(Routes.RITUALS)
            target == "pharmacy" || target == "meds" || target == "medications" || target == "doses" || target == "inventory" ->
                navController.navigate(Routes.PHARMACY) { launchSingleTop = true }
            target == "ai_capture" || target == "camera" || target == "scan" ->
                openAiCapture(mode = "image")
            target == "ai_audio" || target == "audio" ->
                openAiCapture(mode = "audio")
            target == "supplies" || target == "supplies_archive" || target == "archive" || target == "custody" ->
                openSuppliesArchive(0)
            target == "mashaaer_map" || target == "map" || target == "mashaaer" || target == "locations" -> {
                initialMapPilgrimId = ""
                navController.navigate(Routes.MASHAAER_MAP) { launchSingleTop = true }
            }
            target == "alerts" -> navController.navigate(Routes.ALERTS) { launchSingleTop = true }
            target == "reports" -> navigateTopTab(Routes.REPORTS)
            target == "reports_export" || target == "export_report" || target == "pdf" ->
                openReportScreen(ReportType.CAMPAIGN)
            target == "instructions" -> navController.navigate(Routes.INSTRUCTIONS) { launchSingleTop = true }
            target == "linking" || target == "link" -> navController.navigate(Routes.LINKING) { launchSingleTop = true }
            target == "join" -> navController.navigate(Routes.JOIN) { launchSingleTop = true }
            target == "settings" || target == "theme" || target == "appearance" || target == "preferences" || target == "account" || target == "dark_mode" ->
                navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
            target.startsWith("pilgrim:") -> {
                val id = target.removePrefix("pilgrim:")
                if (id.isNotBlank()) navController.navigate("pilgrims/$id") { launchSingleTop = true }
            }
        }
    }

    LaunchedEffect(pendingNavTarget) {
        val target = pendingNavTarget
        if (!target.isNullOrBlank()) {
            handleAiNavigation(target.lowercase())
            onConsumePendingNavTarget()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        SUPERVISOR_TABS.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        SUPERVISOR_TABS.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTopTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                HaramainScreenBackdrop(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (workspaceState) {
                        UiStreamState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        is UiStreamState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(workspaceState.message, color = MaterialTheme.colorScheme.error)
                                Button(onClick = onSignOut) { Text("إعادة تسجيل الدخول") }
                            }
                        }
                        is UiStreamState.Success -> {
                            val workspace = workspaceState.data
                            val openEmergencies = remember(workspace.alerts) {
                                workspace.alerts
                                    .filter { it.isEmergencyHealthAlert }
                                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
                            }
                            val pilgrimsById = remember(workspace.pilgrims) {
                                workspace.pilgrims.associateBy { it.id }
                            }

                            // Dispatch instant system push notifications & emergency chime/vibration for urgent health alerts
                            LaunchedEffect(workspace.alerts, appSettings.supervisorAlertsEnabled) {
                                val unresolved = workspace.alerts.filter {
                                    !it.resolved && (it.isEmergencyHealthAlert || appSettings.supervisorAlertsEnabled)
                                }
                                if (unresolved.isNotEmpty()) {
                                    val seen = DoseNotificationHelper.getNotifiedAlertIds(context, currentUserId)
                                    val fresh = unresolved.filter { it.id !in seen }
                                    if (fresh.isNotEmpty()) {
                                        fresh.take(4).forEach { alert ->
                                            DoseNotificationHelper.showSupervisorAlertNotification(
                                                context = context,
                                                alertId = alert.id,
                                                title = alert.title,
                                                body = alert.message,
                                                pilgrimId = alert.pilgrimId,
                                                urgent = alert.severity == "high",
                                                isEmergency = alert.isEmergencyHealthAlert
                                            )
                                        }
                                        DoseNotificationHelper.markAlertsNotified(
                                            context = context,
                                            userId = currentUserId,
                                            ids = fresh.map { it.id }
                                        )
                                    }
                                }

                                val newEmergencies = openEmergencies.filter {
                                    it.id !in alarmedEmergencyIds && it.id !in acknowledgedEmergencyIds
                                }
                                if (newEmergencies.isNotEmpty()) {
                                    EmergencyAlarmHelper.triggerEmergencyFeedback(context)
                                    alarmedEmergencyIds = alarmedEmergencyIds + newEmergencies.map { it.id }
                                }
                            }

                            val aiCallbacks = remember(mainVm, navController) {
                                AiCommandCallbacks(
                                    mainVm = mainVm,
                                    onNavigate = { target -> handleAiNavigation(target) },
                                    onApplyPilgrimSearch = { query, filter, sort ->
                                        if (query != null) mainVm.setSearchQuery(query)
                                        if (filter != null) mainVm.setPilgrimFilter(filter)
                                        if (sort != null) mainVm.setPilgrimSort(sort)
                                    },
                                    onOpenReport = { type, pId, gId, filteredIds, filterSummary ->
                                        openReportScreen(
                                            type = type,
                                            pilgrimId = pId,
                                            groupId = gId,
                                            filteredIds = filteredIds,
                                            filterSummary = filterSummary
                                        )
                                    }
                                )
                            }

                            Column(modifier = Modifier.fillMaxSize()) {
                                PersistentEmergencyTopBanner(
                                    emergencies = openEmergencies,
                                    pilgrimsById = pilgrimsById,
                                    onOpenEmergency = { alertId ->
                                        forcedOverlayAlertId = alertId
                                    },
                                    onCallPilgrim = { phone -> dialPhone(context, phone) }
                                )

                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    NavHost(
                                        navController = navController,
                                        startDestination = Routes.DASHBOARD
                                    ) {
                                composable(Routes.DASHBOARD) {
                                    DashboardScreen(
                                        workspace = workspace,
                                        supervisorUid = currentUserId,
                                        isBusy = isBusy,
                                        onOpenVoiceCommand = { showVoiceSheet = true },
                                        onOpenAiCapture = { mode -> openAiCapture(mode = mode) },
                                        onOpenSuppliesArchive = { openSuppliesArchive(0) },
                                        onOpenAssistant = { navigateTopTab(Routes.ASSISTANT) },
                                        onOpenAlerts = { navController.navigate(Routes.ALERTS) },
                                        onOpenInstructions = { navController.navigate(Routes.INSTRUCTIONS) },
                                        onOpenJoinPilgrim = { navController.navigate(Routes.LINKING) },
                                        onOpenPilgrims = {
                                            caravanSubTab = 0
                                            navigateTopTab(Routes.CARAVAN)
                                        },
                                        onOpenNewPilgrim = { navController.navigate(Routes.PILGRIM_NEW) },
                                        onOpenPilgrimDetail = { id -> navController.navigate("pilgrims/$id") },
                                        onOpenGroups = {
                                            caravanSubTab = 1
                                            navigateTopTab(Routes.CARAVAN)
                                        },
                                        onOpenPharmacy = { navController.navigate(Routes.PHARMACY) { launchSingleTop = true } },
                                        onOpenMashaaerMap = {
                                            initialMapPilgrimId = ""
                                            navController.navigate(Routes.MASHAAER_MAP) { launchSingleTop = true }
                                        },
                                         onOpenRituals = { navigateTopTab(Routes.RITUALS) },
                                         onOpenReport = { type -> openReportScreen(type) },
                                         onOpenSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                                         onConfirmDose = { pid, linked, medId, time ->
                                             mainVm.confirmDose(currentUserId, pid, linked, medId, time, "supervisor")
                                         },
                                         onUndoDose = { logId -> mainVm.undoDose(currentUserId, logId) },
                                         onLoadDemo = { mainVm.loadDemoData() },
                                         onClearDemo = { mainVm.clearDemoData() },
                                         onSignOut = onSignOut
                                     )
                                 }

                                composable(Routes.ASSISTANT) {
                                    AssistantScreen(
                                        workspace = workspace,
                                        messages = aiMessages,
                                        isStreaming = aiStreaming,
                                        errorMessage = aiError,
                                        onSendPrompt = { prompt ->
                                            assistantVm.sendChatPrompt(workspace, prompt, aiCallbacks)
                                        },
                                        onResetChat = { assistantVm.resetChat() },
                                        onSendAsInstruction = { draft ->
                                            pendingInstructionDraft = draft
                                            navController.navigate(Routes.INSTRUCTIONS)
                                        },
                                        onConfirmAction = { msgId ->
                                            assistantVm.executePendingAction(
                                                messageId = msgId,
                                                workspace = workspace,
                                                callbacks = aiCallbacks
                                            )
                                        },
                                        onCancelAction = { msgId -> assistantVm.cancelPendingAction(msgId) },
                                        onOpenAiCapture = { mode -> openAiCapture(mode = mode) },
                                        onOpenReport = { type -> openReportScreen(type) },
                                        onToast = { mainVm.setStatusMessage(it) }
                                    )
                                }

                                composable(Routes.CARAVAN) {
                                    CaravanHubScreen(
                                        workspace = workspace,
                                        initialSubTab = caravanSubTab,
                                        isBusy = isBusy,
                                        searchQuery = searchQuery,
                                        activeFilter = pilgrimFilter,
                                        activeSort = pilgrimSort,
                                        onSearchChange = mainVm::setSearchQuery,
                                        onFilterChange = mainVm::setPilgrimFilter,
                                        onSortChange = mainVm::setPilgrimSort,
                                        onOpenNewPilgrim = { navController.navigate(Routes.PILGRIM_NEW) },
                                        onOpenPilgrimDetail = { id -> navController.navigate("pilgrims/$id") },
                                        onToggleDelay = { p, delayed ->
                                            val gName = workspace.groups.firstOrNull { it.id == p.groupId }?.name.orEmpty()
                                            mainVm.updatePilgrimDelayStatus(p, delayed, gName, "")
                                        },
                                        onAddGroup = mainVm::addGroup,
                                        onUpdateGroup = mainVm::updateGroup,
                                        onDeleteGroup = mainVm::deleteGroup,
                                        onSaveCampaign = mainVm::saveCampaign,
                                        onGeneratePlan = mainVm::generateTamattuPlan,
                                        onAddMovement = mainVm::addMovement,
                                        onDeleteMovement = mainVm::deleteMovement,
                                        onOpenReport = { type -> openReportScreen(type) },
                                        onExportPilgrimsPdf = { filteredIds, summary ->
                                            openReportScreen(
                                                type = ReportType.PILGRIMS_LIST,
                                                filteredIds = filteredIds,
                                                filterSummary = summary
                                            )
                                        },
                                        onExportGroupPdf = { grpId ->
                                            openReportScreen(
                                                type = ReportType.GROUP,
                                                groupId = grpId
                                            )
                                        },
                                        onOpenLinking = { navController.navigate(Routes.LINKING) },
                                        onOpenMashaaerMap = {
                                            initialMapPilgrimId = ""
                                            navController.navigate(Routes.MASHAAER_MAP) { launchSingleTop = true }
                                        },
                                        onVoiceError = { mainVm.setStatusMessage(it) }
                                    )
                                }

                                composable(Routes.RITUALS) {
                                    RitualsScreen(
                                        workspace = workspace,
                                        isBusy = isBusy,
                                        onToggleRitualStep = mainVm::saveRitualStep,
                                        onGeneratePlan = mainVm::generateTamattuPlan,
                                        onAddMovement = mainVm::addMovement,
                                        onDeleteMovement = mainVm::deleteMovement,
                                        onOpenReport = { type -> openReportScreen(type) },
                                        onVoiceError = { mainVm.setStatusMessage(it) }
                                    )
                                }

                                composable(Routes.PHARMACY) {
                                    PharmacyScreen(
                                        workspace = workspace,
                                        isBusy = isBusy,
                                        onBack = { navController.popBackStack() },
                                        onOpenPilgrimDetail = { id -> navController.navigate("pilgrims/$id") },
                                        onConfirmDose = { pid, linked, medId, time ->
                                            mainVm.confirmDose(currentUserId, pid, linked, medId, time, "supervisor")
                                        },
                                        onUndoDose = { logId -> mainVm.undoDose(currentUserId, logId) },
                                        onSaveInventoryItem = mainVm::saveInventoryItem,
                                        onAdjustInventoryQuantity = mainVm::adjustInventoryQuantity,
                                        onDeleteInventoryItem = mainVm::deleteInventoryItem,
                                        onDispenseFromStock = mainVm::dispenseMedication,
                                        onDispenseCustom = mainVm::dispenseCustomMedication,
                                        onDeleteDispenseLog = mainVm::deleteDispenseLog,
                                        onOpenAiCapture = { openAiCapture(mode = "image") },
                                        onOpenReport = { type -> openReportScreen(type) },
                                        onToast = { mainVm.setStatusMessage(it) }
                                    )
                                }

                                composable(Routes.ALERTS) {
                                    AlertsScreen(
                                        workspace = workspace,
                                        onBack = { navController.popBackStack() },
                                        onOpenPilgrimDetail = { id -> navController.navigate("pilgrims/$id") },
                                        onOpenPharmacy = { navController.navigate(Routes.PHARMACY) { launchSingleTop = true } },
                                        onConfirmDose = { pid, linked, medId, time ->
                                            mainVm.confirmDose(currentUserId, pid, linked, medId, time, "supervisor")
                                        },
                                        onUndoDose = { logId -> mainVm.undoDose(currentUserId, logId) },
                                        onResolveAlert = { alertId -> mainVm.resolveSupervisorAlert(alertId, true) },
                                        onResolveAllAlerts = { ids -> mainVm.resolveAllSupervisorAlerts(ids) },
                                        onTriggerEmergency = { p, reason ->
                                            val gName = workspace.groups.firstOrNull { it.id == p.groupId }?.name.orEmpty()
                                            mainVm.triggerHealthEmergency(p, reason, gName)
                                        },
                                        onOpenReport = { type -> openReportScreen(type) }
                                    )
                                }

                                composable(Routes.REPORTS) {
                                    ReportsScreen(
                                        workspace = workspace,
                                        initialType = activeReportRequest.type,
                                        initialPilgrimId = activeReportRequest.pilgrimId,
                                        initialGroupId = activeReportRequest.groupId,
                                        initialFilteredPilgrimIds = activeReportRequest.filteredPilgrimIds,
                                        initialFilterSummary = activeReportRequest.filterSummary,
                                        initialTab = reportsInitialTab,
                                        showBackButton = reportsOpenedContextually,
                                        onBack = { navController.popBackStack() },
                                        onOpenMashaaerMap = {
                                            initialMapPilgrimId = ""
                                            navController.navigate(Routes.MASHAAER_MAP) { launchSingleTop = true }
                                        },
                                        onMessage = { mainVm.setStatusMessage(it) }
                                    )
                                }

                                composable(Routes.INSTRUCTIONS) {
                                    InstructionsScreen(
                                        workspace = workspace,
                                        initialDraftText = pendingInstructionDraft,
                                        aiDraftState = aiDraftState,
                                        isBusy = isBusy,
                                        onBack = { navController.popBackStack() },
                                        onClearInitialDraft = { pendingInstructionDraft = "" },
                                        onPolishWithAi = { seed, targetLabel, urgent, onReady ->
                                            assistantVm.draftInstruction(workspace, seed, targetLabel, urgent, onReady)
                                        },
                                        onSendInstruction = mainVm::sendInstruction,
                                        onDeleteInstruction = mainVm::deleteInstruction,
                                        onOpenReport = { type -> openReportScreen(type) },
                                        onToast = { mainVm.setStatusMessage(it) }
                                    )
                                }

                                composable(Routes.LINKING) {
                                    LinkingCenterScreen(
                                        workspace = workspace,
                                        isBusy = isBusy,
                                        onBack = { navController.popBackStack() },
                                        onRotateCode = { pilgrim, onGenerated ->
                                            mainVm.rotateAccessCode(pilgrim, onGenerated)
                                        },
                                        onEnsureAllCodes = mainVm::ensureMissingAccessCodes,
                                        onUnlinkDevice = mainVm::unlinkPilgrimDevice,
                                        onOpenJoinAsPilgrim = { navController.navigate(Routes.JOIN) },
                                        onOpenPhonePreview = { id -> navController.navigate("watch/$id") },
                                        onOpenPilgrimDetail = { id -> navController.navigate("pilgrims/$id") },
                                        onOpenNewPilgrim = { navController.navigate(Routes.PILGRIM_NEW) },
                                        onOpenReport = { type -> openReportScreen(type) },
                                        onToast = { mainVm.setStatusMessage(it) }
                                    )
                                }

                                composable(Routes.JOIN) {
                                    JoinPilgrimScreen(
                                        isBusy = isBusy,
                                        onBack = { navController.popBackStack() },
                                        onClaimCode = { code -> mainVm.claimAccessCode(code) }
                                    )
                                }

                                composable(Routes.PILGRIM_NEW) {
                                    PilgrimFormScreen(
                                        existing = null,
                                        workspace = workspace,
                                        isBusy = isBusy,
                                        onBack = { navController.popBackStack() },
                                        onVoiceError = { mainVm.setStatusMessage(it) },
                                        onSave = { fullName, gender, age, phone, passportNo, visaNo, qrPayload, address, country, hotelName, roomNo, bedNo, egyptName, egyptPhone, healthStatus, conditions, habits, commitments, groupId, notes ->
                                            mainVm.savePilgrim(
                                                null, workspace.pilgrims.size, fullName, gender, age, phone,
                                                passportNo, visaNo, qrPayload, address, country, hotelName,
                                                roomNo, bedNo, egyptName, egyptPhone, healthStatus,
                                                conditions, habits, commitments, groupId, notes
                                            ) { newId ->
                                                navController.popBackStack()
                                                navController.navigate("pilgrims/$newId")
                                            }
                                        }
                                    )
                                }

                                composable(
                                    route = Routes.PILGRIM_DETAIL,
                                    arguments = listOf(navArgument("pilgrimId") { type = NavType.StringType })
                                ) { entry ->
                                    val pid = entry.arguments?.getString("pilgrimId").orEmpty()
                                    PilgrimDetailScreen(
                                        pilgrimId = pid,
                                        workspace = workspace,
                                        aiBriefState = pilgrimBriefs[pid] ?: AiTaskState.Idle,
                                        onBack = { navController.popBackStack() },
                                        onEditPilgrim = { id -> navController.navigate("pilgrims/$id/edit") },
                                        onOpenPhonePreview = { id -> navController.navigate("watch/$id") },
                                        onSummarizeWithAi = { p -> assistantVm.summarizePilgrim(workspace, p) },
                                        onRotateCode = { p -> mainVm.rotateAccessCode(p) },
                                        onUnlinkDevice = mainVm::unlinkPilgrimDevice,
                                        onKeepDemo = mainVm::keepDemoPilgrim,
                                        onDeletePilgrim = { p ->
                                            mainVm.deletePilgrim(p) { navController.popBackStack() }
                                        },
                                        onUpdateHealthStatus = { p, newStatus ->
                                            val gName = workspace.groups.firstOrNull { it.id == p.groupId }?.name.orEmpty()
                                            mainVm.updatePilgrimHealthStatus(p, newStatus, gName)
                                        },
                                        onUpdateDelayStatus = { p, delayed, note ->
                                            val gName = workspace.groups.firstOrNull { it.id == p.groupId }?.name.orEmpty()
                                            mainVm.updatePilgrimDelayStatus(p, delayed, gName, note)
                                        },
                                        onTriggerEmergency = { p, reason ->
                                            val gName = workspace.groups.firstOrNull { it.id == p.groupId }?.name.orEmpty()
                                            mainVm.triggerHealthEmergency(p, reason, gName)
                                        },
                                        onSaveMedication = mainVm::saveMedication,
                                        onDeleteMedication = mainVm::deleteMedication,
                                        onDispenseFromStock = mainVm::dispenseMedication,
                                        onDispenseCustom = mainVm::dispenseCustomMedication,
                                        onOpenPharmacy = { navController.navigate(Routes.PHARMACY) { launchSingleTop = true } },
                                        onOpenAiCaptureForPilgrim = { targetId -> openAiCapture(mode = "image", pilgrimId = targetId) },
                                        onOpenSuppliesArchive = { openSuppliesArchive(1) },
                                        onOpenOnMap = { targetId ->
                                            initialMapPilgrimId = targetId
                                            navController.navigate(Routes.MASHAAER_MAP) { launchSingleTop = true }
                                        },
                                        onConfirmDose = { pId, linked, mId, time ->
                                            mainVm.confirmDose(currentUserId, pId, linked, mId, time, "supervisor")
                                        },
                                        onUndoDose = { logId -> mainVm.undoDose(currentUserId, logId) },
                                        onOpenReport = { type, targetPilgrimId ->
                                            openReportScreen(type, pilgrimId = targetPilgrimId)
                                        },
                                        onToast = { mainVm.setStatusMessage(it) }
                                    )
                                }

                                composable(
                                    route = Routes.PILGRIM_EDIT,
                                    arguments = listOf(navArgument("pilgrimId") { type = NavType.StringType })
                                ) { entry ->
                                    val pid = entry.arguments?.getString("pilgrimId").orEmpty()
                                    val existing = workspace.pilgrims.firstOrNull { it.id == pid }
                                    PilgrimFormScreen(
                                        existing = existing,
                                        workspace = workspace,
                                        isBusy = isBusy,
                                        onBack = { navController.popBackStack() },
                                        onVoiceError = { mainVm.setStatusMessage(it) },
                                        onSave = { fullName, gender, age, phone, passportNo, visaNo, qrPayload, address, country, hotelName, roomNo, bedNo, egyptName, egyptPhone, healthStatus, conditions, habits, commitments, groupId, notes ->
                                            mainVm.savePilgrim(
                                                existing, workspace.pilgrims.size, fullName, gender, age, phone,
                                                passportNo, visaNo, qrPayload, address, country, hotelName,
                                                roomNo, bedNo, egyptName, egyptPhone, healthStatus,
                                                conditions, habits, commitments, groupId, notes
                                            ) {
                                                navController.popBackStack()
                                            }
                                        }
                                    )
                                }

                                composable(
                                    route = Routes.WATCH_PILGRIM,
                                    arguments = listOf(navArgument("pilgrimId") { type = NavType.StringType })
                                ) { entry ->
                                    val pid = entry.arguments?.getString("pilgrimId").orEmpty()
                                    val bundle = mainVm.buildPreviewBundle(pid, workspace)
                                    if (bundle == null) {
                                        Box(Modifier.fillMaxSize(), Alignment.Center) {
                                            Text("الحاج غير موجود.")
                                        }
                                    } else {
                                        PilgrimPhoneScreen(
                                            bundle = bundle,
                                            isBusy = isBusy,
                                            onBackFromPreview = { navController.popBackStack() },
                                            onConfirmDose = { medId, timeLabel ->
                                                mainVm.confirmDose(
                                                    supervisorUid = currentUserId,
                                                    pilgrimId = pid,
                                                    linkedUserId = bundle.pilgrim.linkedUserId,
                                                    medicationId = medId,
                                                    timeLabel = timeLabel,
                                                    confirmedBy = "supervisor"
                                                )
                                            },
                                            onUndoDose = { logId ->
                                                mainVm.undoDose(currentUserId, logId)
                                            },
                                            onMarkInstructionRead = { insId ->
                                                mainVm.markInstructionRead(
                                                    supervisorUid = currentUserId,
                                                    instructionId = insId,
                                                    pilgrimId = pid,
                                                    linkedUserId = bundle.pilgrim.linkedUserId
                                                )
                                            },
                                            onSendEmergencyDistress = { reason, onSent ->
                                                mainVm.sendPilgrimEmergencyDistress(
                                                    supervisorUid = currentUserId,
                                                    pilgrim = bundle.pilgrim,
                                                    groupName = bundle.groupName,
                                                    reason = reason,
                                                    onSent = onSent
                                                )
                                            },
                                            onUpdateMyLocation = { zone, lat, lng, note, source ->
                                                mainVm.updatePilgrimLocation(
                                                    pilgrim = bundle.pilgrim,
                                                    zone = zone,
                                                    latitude = lat,
                                                    longitude = lng,
                                                    note = note,
                                                    source = source
                                                )
                                            },
                                            onOpenSettings = {
                                                navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                                            },
                                            onToast = { mainVm.setStatusMessage(it) }
                                        )
                                    }
                                }

                                composable(Routes.AI_CAPTURE) {
                                    AiCaptureScreen(
                                        workspace = workspace,
                                        captureState = aiCaptureState,
                                        initialMode = aiCaptureMode,
                                        initialPilgrimId = aiCapturePilgrimId,
                                        isBusy = isBusy,
                                        onBack = { navController.popBackStack() },
                                        onAnalyzeImage = { bitmap, pilgrim, hint ->
                                            assistantVm.analyzeCapturedImage(workspace, bitmap, pilgrim, hint)
                                        },
                                        onAnalyzeAudio = { bytes, pilgrim, hint ->
                                            assistantVm.analyzeRecordedAudio(workspace, bytes, "audio/mp4", pilgrim, hint)
                                        },
                                        onUpdateResult = assistantVm::updateCaptureResult,
                                        onCommitDistribution = { mode, title, summary, transcript, items, archiveOnly, onDone ->
                                            mainVm.commitAiCaptureDistribution(
                                                captureMode = mode,
                                                title = title,
                                                summary = summary,
                                                transcript = transcript,
                                                items = items,
                                                archiveOnly = archiveOnly,
                                                workspace = workspace,
                                                onCompleted = onDone
                                            )
                                        },
                                        onClearCapture = assistantVm::clearAiCaptureState,
                                        onOpenArchive = {
                                            openSuppliesArchive(2)
                                        },
                                        onToast = { mainVm.setStatusMessage(it) }
                                    )
                                }

                                composable(Routes.SUPPLIES_ARCHIVE) {
                                    SuppliesArchiveScreen(
                                        workspace = workspace,
                                        initialTab = suppliesInitialTab,
                                        isBusy = isBusy,
                                        onBack = { navController.popBackStack() },
                                        onOpenAiCapture = { mode -> openAiCapture(mode = mode) },
                                        onOpenPilgrimDetail = { id -> navController.navigate("pilgrims/$id") },
                                        onSaveSupplyItem = mainVm::saveSupplyItem,
                                        onAdjustSupplyQuantity = mainVm::adjustSupplyQuantity,
                                        onToggleSupplyArchiveStatus = mainVm::toggleSupplyArchiveStatus,
                                        onDeleteSupplyItem = mainVm::deleteSupplyItem,
                                        onDeleteAiArchive = mainVm::deleteAiCaptureArchive
                                    )
                                }

                                composable(Routes.MASHAAER_MAP) {
                                    MashaaerMapScreen(
                                        workspace = workspace,
                                        initialSelectedPilgrimId = initialMapPilgrimId,
                                        isBusy = isBusy,
                                        onBack = { navController.popBackStack() },
                                        onOpenPilgrimDetail = { id -> navController.navigate("pilgrims/$id") },
                                        onUpdatePilgrimLocation = { pilgrim, zone, lat, lng, note, source ->
                                            mainVm.updatePilgrimLocation(pilgrim, zone, lat, lng, note, source)
                                        },
                                        onUpdateGroupLocation = { groupId, groupName, zone, lat, lng, note, syncMembers ->
                                            mainVm.updateGroupLocation(groupId, groupName, zone, lat, lng, note, syncMembers)
                                        },
                                        onOpenReport = { type -> openReportScreen(type) },
                                        onToast = { mainVm.setStatusMessage(it) }
                                    )
                                }

                                composable(Routes.SETTINGS) {
                                    SettingsScreen(
                                        isSupervisor = true,
                                        workspace = workspace,
                                        isBusy = isBusy,
                                        onBack = { navController.popBackStack() },
                                        onSaveCampaignProfile = { title, hotelName, supervisorName, supervisorPhone ->
                                            val c = workspace.campaign
                                            mainVm.saveCampaign(
                                                title = title,
                                                startDate = c.startDate,
                                                days = c.days,
                                                hotelName = hotelName,
                                                supervisorName = supervisorName,
                                                supervisorPhone = supervisorPhone,
                                                notes = c.notes,
                                                arafahDate = c.arafahDate
                                            )
                                        },
                                        onLoadDemo = { mainVm.loadDemoData() },
                                        onClearDemo = { mainVm.clearDemoData() },
                                        onSwitchAccount = onSwitchAccount,
                                        onSignOut = onSignOut,
                                        onToast = { mainVm.setStatusMessage(it) }
                                    )
                                }
                            }
                                }
                            }

                            val overlayAlert = openEmergencies.firstOrNull { it.id == forcedOverlayAlertId }
                                ?: openEmergencies.firstOrNull { it.id !in acknowledgedEmergencyIds }

                            if (overlayAlert != null) {
                                val emergencyPilgrim = pilgrimsById[overlayAlert.pilgrimId]
                                SupervisorEmergencyAlertDialog(
                                    alert = overlayAlert,
                                    pilgrim = emergencyPilgrim,
                                    totalOpenEmergencies = openEmergencies.size,
                                    onCallPilgrim = { phone ->
                                        EmergencyAlarmHelper.stopEmergencyFeedback()
                                        dialPhone(context, phone)
                                    },
                                    onCallEmergencyContact = { phone ->
                                        EmergencyAlarmHelper.stopEmergencyFeedback()
                                        dialPhone(context, phone)
                                    },
                                    onOpenPilgrimDetail = { targetPid ->
                                        EmergencyAlarmHelper.stopEmergencyFeedback()
                                        acknowledgedEmergencyIds = acknowledgedEmergencyIds + overlayAlert.id
                                        forcedOverlayAlertId = null
                                        navController.navigate("pilgrims/$targetPid") { launchSingleTop = true }
                                    },
                                    onResolveAlert = { alertId ->
                                        EmergencyAlarmHelper.stopEmergencyFeedback()
                                        acknowledgedEmergencyIds = acknowledgedEmergencyIds + alertId
                                        forcedOverlayAlertId = null
                                        mainVm.resolveSupervisorAlert(alertId, true)
                                    },
                                    onKeepAndMinimize = { alertId ->
                                        EmergencyAlarmHelper.stopEmergencyFeedback()
                                        acknowledgedEmergencyIds = acknowledgedEmergencyIds + alertId
                                        forcedOverlayAlertId = null
                                    }
                                )
                            }

                            val showGlobalVoiceFab = appSettings.showFloatingVoiceFab &&
                                currentRoute != Routes.JOIN &&
                                currentRoute != Routes.WATCH_PILGRIM &&
                                currentRoute != Routes.REPORTS &&
                                currentRoute != Routes.AI_CAPTURE &&
                                currentRoute != Routes.MASHAAER_MAP &&
                                currentRoute != Routes.SETTINGS
                            if (showGlobalVoiceFab) {
                                FloatingVoiceCommandButton(
                                    onClick = { showVoiceSheet = true },
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(
                                            start = 16.dp,
                                            bottom = if (currentRoute == Routes.ASSISTANT) 84.dp else 16.dp
                                        )
                                )
                            }

                            if (showVoiceSheet) {
                                GlobalVoiceCommandSheet(
                                    onDismiss = { showVoiceSheet = false },
                                    onExecuteInAssistant = { spokenCommand ->
                                        showVoiceSheet = false
                                        assistantVm.runVoiceCommand(
                                            workspace = workspace,
                                            rawSpokenCommand = spokenCommand,
                                            autoExecuteEdits = appSettings.voiceAutoExecuteEdits,
                                            callbacks = aiCallbacks
                                        )
                                    },
                                    onAnalyzeVoiceAudio = { bytes ->
                                        showVoiceSheet = false
                                        assistantVm.analyzeRecordedAudio(workspace, bytes, "audio/mp4")
                                        openAiCapture(mode = "audio", preserveState = true)
                                    },
                                    onOpenAiCamera = {
                                        showVoiceSheet = false
                                        openAiCapture(mode = "image")
                                    },
                                    onToast = { mainVm.setStatusMessage(it) }
                                )
                            }

                            VoiceCommandQuickOverlay(
                                state = voiceOverlayState,
                                onConfirm = { assistantVm.confirmVoiceOverlayAction(workspace, aiCallbacks) },
                                onCancel = { assistantVm.cancelVoiceOverlayAction() },
                                onOpenInAssistant = { assistantVm.openVoiceOverlayInAssistant(aiCallbacks) },
                                onDismissError = { assistantVm.dismissVoiceOverlay() },
                                modifier = Modifier.align(Alignment.TopCenter)
                            )
                        }
                    }
                }
            }
        }
    }
}
