package com.example.ui.navigation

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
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
import com.example.core.attemptAutoSignIn
import com.example.core.signOut
import com.example.model.SupervisorWorkspace
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GroupsScreen
import com.example.ui.screens.InstructionsScreen
import com.example.ui.screens.JoinPilgrimScreen
import com.example.ui.screens.PilgrimDetailScreen
import com.example.ui.screens.PilgrimFormScreen
import com.example.ui.screens.PilgrimPhoneScreen
import com.example.ui.screens.PilgrimsScreen
import com.example.ui.screens.TripScreen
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
    const val PILGRIMS = "pilgrims"
    const val GROUPS = "groups"
    const val TRIP = "trip"
    const val ALERTS = "alerts"
    const val INSTRUCTIONS = "instructions"
    const val JOIN = "join"
    const val PILGRIM_NEW = "pilgrims/new"
    const val PILGRIM_DETAIL = "pilgrims/{pilgrimId}"
    const val PILGRIM_EDIT = "pilgrims/{pilgrimId}/edit"
    const val WATCH_PILGRIM = "watch/{pilgrimId}"
}

private data class TopTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val SUPERVISOR_TABS = listOf(
    TopTabItem(Routes.DASHBOARD, "متابعة", Icons.Default.Home, "tab_dashboard"),
    TopTabItem(Routes.ASSISTANT, "المساعد", Icons.Default.AutoAwesome, "tab_assistant"),
    TopTabItem(Routes.PILGRIMS, "الحجاج", Icons.Default.People, "tab_pilgrims"),
    TopTabItem(Routes.GROUPS, "المجموعات", Icons.Default.Groups, "tab_groups"),
    TopTabItem(Routes.TRIP, "الرحلة", Icons.Default.DirectionsBus, "tab_trip")
)

@Composable
fun AppNavigation() {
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
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center
                ) {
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

        is RoleRoute.Error -> {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background
            ) { padding ->
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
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

        is RoleRoute.LinkedPilgrim -> {
            val link = role.link
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background
            ) { padding ->
                Box(modifier = Modifier.fillMaxSize().padding(padding)) {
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
                                onLeavePilgrimMode = { mainVm.leavePilgrimMode() },
                                onSignOut = onSignOut,
                                onToast = { mainVm.setStatusMessage(it) }
                            )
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
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showChrome = currentRoute in SUPERVISOR_TABS.map { it.route }

    val searchQuery by mainVm.searchQuery.collectAsStateWithLifecycle()
    val pilgrimFilter by mainVm.pilgrimFilter.collectAsStateWithLifecycle()
    val pilgrimSort by mainVm.pilgrimSort.collectAsStateWithLifecycle()

    val aiMessages by assistantVm.messages.collectAsStateWithLifecycle()
    val aiStreaming by assistantVm.isStreaming.collectAsStateWithLifecycle()
    val aiError by assistantVm.chatError.collectAsStateWithLifecycle()
    val aiDraftState by assistantVm.draftState.collectAsStateWithLifecycle()
    val pilgrimBriefs by assistantVm.pilgrimBriefStates.collectAsStateWithLifecycle()

    var pendingInstructionDraft by remember { mutableStateOf("") }

    fun navigateTopTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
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
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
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
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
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
                            NavHost(
                                navController = navController,
                                startDestination = Routes.DASHBOARD
                            ) {
                                composable(Routes.DASHBOARD) {
                                    DashboardScreen(
                                        workspace = workspace,
                                        supervisorUid = currentUserId,
                                        isBusy = isBusy,
                                        onOpenAssistant = { navigateTopTab(Routes.ASSISTANT) },
                                        onOpenAlerts = { navController.navigate(Routes.ALERTS) },
                                        onOpenInstructions = { navController.navigate(Routes.INSTRUCTIONS) },
                                        onOpenJoinPilgrim = { navController.navigate(Routes.JOIN) },
                                        onOpenPilgrims = { navigateTopTab(Routes.PILGRIMS) },
                                        onOpenNewPilgrim = { navController.navigate(Routes.PILGRIM_NEW) },
                                        onOpenPilgrimDetail = { id -> navController.navigate("pilgrims/$id") },
                                        onOpenGroups = { navigateTopTab(Routes.GROUPS) },
                                        onOpenTrip = { navigateTopTab(Routes.TRIP) },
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
                                        onSendPrompt = { prompt -> assistantVm.sendChatPrompt(workspace, prompt) },
                                        onResetChat = { assistantVm.resetChat() },
                                        onSendAsInstruction = { draft ->
                                            pendingInstructionDraft = draft
                                            navController.navigate(Routes.INSTRUCTIONS)
                                        },
                                        onToast = { mainVm.setStatusMessage(it) }
                                    )
                                }

                                composable(Routes.PILGRIMS) {
                                    PilgrimsScreen(
                                        workspace = workspace,
                                        searchQuery = searchQuery,
                                        activeFilter = pilgrimFilter,
                                        activeSort = pilgrimSort,
                                        onSearchChange = mainVm::setSearchQuery,
                                        onFilterChange = mainVm::setPilgrimFilter,
                                        onSortChange = mainVm::setPilgrimSort,
                                        onOpenNewPilgrim = { navController.navigate(Routes.PILGRIM_NEW) },
                                        onOpenPilgrimDetail = { id -> navController.navigate("pilgrims/$id") }
                                    )
                                }

                                composable(Routes.GROUPS) {
                                    GroupsScreen(
                                        workspace = workspace,
                                        onAddGroup = mainVm::addGroup,
                                        onUpdateGroup = mainVm::updateGroup,
                                        onDeleteGroup = mainVm::deleteGroup,
                                        onOpenPilgrimDetail = { id -> navController.navigate("pilgrims/$id") }
                                    )
                                }

                                composable(Routes.TRIP) {
                                    TripScreen(
                                        workspace = workspace,
                                        isBusy = isBusy,
                                        onSaveCampaign = mainVm::saveCampaign,
                                        onGeneratePlan = mainVm::generateTamattuPlan,
                                        onAddMovement = mainVm::addMovement,
                                        onDeleteMovement = mainVm::deleteMovement
                                    )
                                }

                                composable(Routes.ALERTS) {
                                    AlertsScreen(
                                        workspace = workspace,
                                        onBack = { navController.popBackStack() },
                                        onOpenPilgrimDetail = { id -> navController.navigate("pilgrims/$id") },
                                        onConfirmDose = { pid, linked, medId, time ->
                                            mainVm.confirmDose(currentUserId, pid, linked, medId, time, "supervisor")
                                        },
                                        onUndoDose = { logId -> mainVm.undoDose(currentUserId, logId) }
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
                                        onDeleteInstruction = mainVm::deleteInstruction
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
                                        aiBriefState = pilgrimBriefs[pid] ?: com.example.viewmodel.AiTaskState.Idle,
                                        onBack = { navController.popBackStack() },
                                        onEditPilgrim = { id -> navController.navigate("pilgrims/$id/edit") },
                                        onOpenPhonePreview = { id -> navController.navigate("watch/$id") },
                                        onSummarizeWithAi = { p -> assistantVm.summarizePilgrim(workspace, p) },
                                        onRotateCode = mainVm::rotateAccessCode,
                                        onUnlinkDevice = mainVm::unlinkPilgrimDevice,
                                        onKeepDemo = mainVm::keepDemoPilgrim,
                                        onDeletePilgrim = { p ->
                                            mainVm.deletePilgrim(p) { navController.popBackStack() }
                                        },
                                        onSaveMedication = mainVm::saveMedication,
                                        onDeleteMedication = mainVm::deleteMedication,
                                        onConfirmDose = { pId, linked, mId, time ->
                                            mainVm.confirmDose(currentUserId, pId, linked, mId, time, "supervisor")
                                        },
                                        onUndoDose = { logId -> mainVm.undoDose(currentUserId, logId) },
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
                                            onToast = { mainVm.setStatusMessage(it) }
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
