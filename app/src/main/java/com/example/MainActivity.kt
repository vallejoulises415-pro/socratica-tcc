package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.ClinicalAiEngine
import com.example.ai.GeminiApiKeyManager
import com.example.auth.AppUser
import com.example.auth.AuthProviderMode
import com.example.auth.LocalAuthManager
import com.example.auth.signOutUser
import com.example.data.TherapyRepository
import com.example.firebase.AppCheckManager
import com.example.firebase.configureAppCheck
import com.example.impulse.ai.ImpulseAiAdvisor
import com.example.impulse.data.ImpulsePrivacyManager
import com.example.impulse.data.LocalImpulseStore
import com.example.impulse.ui.ImpulseModuleScreen
import com.example.impulse.viewmodel.ImpulseViewModel
import com.example.ui.components.AppCheckConfigSheet
import com.example.ui.screens.ActionsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatSessionScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.SocraticaTheme
import com.example.viewmodel.AppTab
import com.example.viewmodel.SessionsUiState
import com.example.viewmodel.TherapyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // MUST run before setContent, ViewModels, or any Firebase operation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            SocraticaTheme {
                SocraticaAppRoot()
            }
        }
    }
}

@Composable
private fun SocraticaAppRoot() {
    val context = LocalContext.current
    val localAuthManager = remember { LocalAuthManager(context.applicationContext) }
    val localProfile by localAuthManager.activeProfile.collectAsStateWithLifecycle()
    val firebaseAuth = remember { runCatching { Firebase.auth }.getOrNull() }
    var firebaseUser by remember { mutableStateOf(firebaseAuth?.currentUser) }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                firebaseUser = auth.currentUser
            }
            firebaseAuth.addAuthStateListener(listener)
            onDispose { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    val currentUser: AppUser? = when {
        firebaseUser != null -> AppUser(
            uid = firebaseUser!!.uid,
            displayName = firebaseUser!!.displayName?.takeIf { it.isNotBlank() } ?: "Consultante",
            authMode = AuthProviderMode.GOOGLE
        )
        localProfile != null -> AppUser(
            uid = localProfile!!.uid,
            displayName = localProfile!!.nickname,
            authMode = AuthProviderMode.NICKNAME
        )
        else -> null
    }

    if (currentUser == null) {
        AuthScreen(
            initialNickname = localAuthManager.lastNickname(),
            onNicknameSignIn = { raw ->
                localAuthManager.signInWithNickname(raw).exceptionOrNull()?.message
            },
            onAuthSuccess = {
                firebaseUser = firebaseAuth?.currentUser
            }
        )
    } else {
        key(currentUser.uid, currentUser.authMode) {
            AuthenticatedWorkspace(
                user = currentUser,
                localAuthManager = localAuthManager
            )
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(
    user: AppUser,
    localAuthManager: LocalAuthManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val vm: TherapyViewModel = viewModel(
        key = "${user.authMode.name}_${user.uid}",
        factory = viewModelFactory {
            initializer {
                TherapyViewModel(
                    repository = TherapyRepository(
                        context = context.applicationContext,
                        authMode = user.authMode,
                        userId = user.uid
                    ),
                    aiEngine = ClinicalAiEngine(appContext = context.applicationContext)
                )
            }
        }
    )

    val impulseVm: ImpulseViewModel = viewModel(
        key = "impulse_${user.authMode.name}_${user.uid}",
        factory = viewModelFactory {
            initializer {
                ImpulseViewModel(
                    store = LocalImpulseStore(context.applicationContext, user.uid),
                    privacyManager = ImpulsePrivacyManager(context.applicationContext, user.uid),
                    aiAdvisor = ImpulseAiAdvisor(context.applicationContext)
                )
            }
        }
    )

    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val activeSessionId by vm.activeSessionId.collectAsStateWithLifecycle()
    val activeSession by vm.activeSession.collectAsStateWithLifecycle()
    val activeMessages by vm.activeMessages.collectAsStateWithLifecycle()
    val chatSendState by vm.chatSendState.collectAsStateWithLifecycle()
    val sessionsState by vm.sessionsState.collectAsStateWithLifecycle()
    val isCreating by vm.isCreatingSession.collectAsStateWithLifecycle()
    val transientBanner by vm.transientBanner.collectAsStateWithLifecycle()
    val recommendedToolCategory by vm.recommendedToolCategory.collectAsStateWithLifecycle()
    val impulseStats by impulseVm.stats.collectAsStateWithLifecycle()
    val impulseDiscreetMode by impulseVm.discreetMode.collectAsStateWithLifecycle()
    var showAppCheckSheet by remember { mutableStateOf(false) }
    var aiConfigRevision by remember { mutableIntStateOf(0) }
    val isDirectGeminiActive = remember(aiConfigRevision) {
        GeminiApiKeyManager.isDirectModeActive(context)
    }
    val isAiReadyLocally = remember(aiConfigRevision) {
        isDirectGeminiActive || AppCheckManager.getSavedDebugToken(context) != null
    }

    if (activeSessionId != null) {
        ChatSessionScreen(
            session = activeSession,
            messages = activeMessages,
            sendState = chatSendState,
            recommendedToolCategory = recommendedToolCategory,
            onSendMessage = { vm.sendMessage(it) },
            onRetryFailed = { vm.retryFailedMessage() },
            onDismissError = { vm.dismissChatError() },
            onBack = { vm.closeChat() }
        )
        return
    }

    val sessions = (sessionsState as? SessionsUiState.Success)?.sessions.orEmpty()
    val errorMsg = transientBanner ?: (sessionsState as? SessionsUiState.Error)?.message

    val navItems = listOf(
        Triple(AppTab.HOME, stringResource(R.string.nav_home), Icons.Outlined.Home to Icons.Filled.Home),
        Triple(AppTab.IMPULSE_RECOVERY, stringResource(R.string.nav_impulse), Icons.Outlined.Shield to Icons.Filled.Shield),
        Triple(AppTab.SESSIONS, stringResource(R.string.nav_sessions), Icons.Outlined.HistoryEdu to Icons.Filled.HistoryEdu),
        Triple(AppTab.ACTIONS, stringResource(R.string.nav_actions), Icons.Outlined.TaskAlt to Icons.Filled.TaskAlt)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.second else icons.first,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { vm.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.second else icons.first,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        AppTab.HOME -> {
                            HomeScreen(
                                userDisplayName = user.displayName,
                                sessions = sessions,
                                isCreating = isCreating,
                                errorMessage = errorMsg,
                                onStartPreset = { preset ->
                                    vm.dismissBanner()
                                    vm.createAndOpenSession(preset)
                                },
                                onResumeSession = { vm.openSession(it) },
                                onToggleActionDone = { id, done -> vm.toggleActionDone(id, done) },
                                onOpenActionsTab = { vm.selectTab(AppTab.ACTIONS) },
                                onOpenAppCheckSettings = { showAppCheckSheet = true },
                                onSignOut = {
                                    if (user.authMode == AuthProviderMode.GOOGLE) {
                                        signOutUser(credentialManager, scope)
                                    } else {
                                        localAuthManager.signOut()
                                    }
                                },
                                isAiReadyLocally = isAiReadyLocally,
                                isUsingDirectGemini = isDirectGeminiActive,
                                impulseStreakDays = impulseStats.currentStreakDays,
                                impulseDiscreetMode = impulseDiscreetMode,
                                onOpenImpulseModule = { vm.selectTab(AppTab.IMPULSE_RECOVERY) }
                            )
                        }

                        AppTab.IMPULSE_RECOVERY -> {
                            ImpulseModuleScreen(
                                vm = impulseVm,
                                isDirectGeminiActive = isDirectGeminiActive,
                                onOpenAiSettings = { showAppCheckSheet = true }
                            )
                        }

                        AppTab.SESSIONS -> {
                            if (sessionsState is SessionsUiState.Loading) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            } else {
                                HistoryScreen(
                                    sessions = sessions,
                                    onOpenSession = { vm.openSession(it) },
                                    onDeleteSession = { vm.deleteSession(it) }
                                )
                            }
                        }

                        AppTab.ACTIONS -> {
                            ActionsScreen(
                                sessions = sessions,
                                onToggleActionDone = { id, done -> vm.toggleActionDone(id, done) },
                                onOpenSession = { vm.openSession(it) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAppCheckSheet) {
        AppCheckConfigSheet(
            onDismiss = {
                showAppCheckSheet = false
                aiConfigRevision++
            }
        )
    }
}
