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
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HistoryEdu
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
import com.example.auth.signOutUser
import com.example.data.TherapyRepository
import com.example.firebase.configureAppCheck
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
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedWorkspace(
                uid = uid,
                displayName = user.displayName
            )
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(
    uid: String,
    displayName: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val vm: TherapyViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                TherapyViewModel(
                    repository = TherapyRepository(context.applicationContext),
                    aiEngine = ClinicalAiEngine()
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

    if (activeSessionId != null) {
        ChatSessionScreen(
            session = activeSession,
            messages = activeMessages,
            sendState = chatSendState,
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
                                userDisplayName = displayName,
                                sessions = sessions,
                                isCreating = isCreating,
                                errorMessage = errorMsg,
                                onStartMode = { mode ->
                                    vm.dismissBanner()
                                    vm.createAndOpenSession(mode)
                                },
                                onResumeSession = { vm.openSession(it) },
                                onToggleActionDone = { id, done -> vm.toggleActionDone(id, done) },
                                onOpenActionsTab = { vm.selectTab(AppTab.ACTIONS) },
                                onSignOut = {
                                    signOutUser(credentialManager, scope)
                                }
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
}
