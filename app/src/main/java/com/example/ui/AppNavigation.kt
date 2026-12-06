package com.example.ui

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VoiceChat
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ai.FirebaseAiDiagnosticEngine
import com.example.auth.AuthFlowContainer
import com.example.auth.AuthRepository
import com.example.auth.AuthViewModel
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.performSignOut
import com.example.billing.BillingManager
import com.example.data.TutorRepository
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.i18n.LanguageStore
import com.example.i18n.stringsFor
import com.example.ai.AiChatViewModel
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DiagnosisResultScreen
import com.example.ui.screens.DiagnosticWorkspaceScreen
import com.example.ui.screens.FormulaNotebookScreen
import com.example.ui.screens.GuidedSolverSessionScreen
import com.example.ui.screens.GuidedSolverWorkspaceScreen
import com.example.ui.screens.KnowledgeGapMapScreen
import com.example.ui.screens.LearningDnaScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.theme.ReverseGapTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_DIAGNOSE = "diagnose"
const val ROUTE_GAP_MAP = "gap_map"
const val ROUTE_NOTEBOOK = "notebook"
const val ROUTE_DNA = "learning_dna"
const val ROUTE_CHAT = "chat"
const val ROUTE_RESULT = "diagnosis_result/{sessionId}"
const val ROUTE_GUIDED_WORKSPACE = "guided_workspace"
const val ROUTE_GUIDED_SESSION = "guided_session/{sessionId}"
const val ROUTE_SUBSCRIPTION = "subscription"
const val ROUTE_SETTINGS = "settings"

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

@Composable
fun ReverseGapAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val languageStore = remember(context) { LanguageStore(context.applicationContext) }
    val language by languageStore.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
    val dailyGoal by languageStore.dailyGoalFlow.collectAsStateWithLifecycle(initialValue = 10)
    val strings = remember(language) { stringsFor(language) }

    val credentialManagerLazy = remember(context) {
        lazy(LazyThreadSafetyMode.NONE) {
            runCatching { CredentialManager.create(context) }.getOrNull()
        }
    }

    val authViewModel: AuthViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                AuthViewModel(AuthRepository(app))
            }
        }
    )

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(400L)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManagerLazy.value,
            onTokenReceived = { token -> authViewModel.signInWithGoogleIdToken(token) },
            onUnauthenticated = {},
            scope = scope,
        )
    }

    val currentUser by authViewModel.currentUser.collectAsStateWithLifecycle()
    val isEmailVerified by authViewModel.isEmailVerified.collectAsStateWithLifecycle()
    val isGoogleUser = currentUser?.providerData?.any { it.providerId == "google.com" } == true
    val isVerifiedOrGoogle = currentUser != null && (isEmailVerified || isGoogleUser)

    val layoutDir = if (language == AppLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        ReverseGapTheme(isArabic = language == AppLanguage.ARABIC) {
            val user = currentUser
            if (user == null || !isVerifiedOrGoogle) {
                AuthFlowContainer(
                    authViewModel = authViewModel,
                    strings = strings,
                    onToggleLanguage = {
                        val next = if (language == AppLanguage.ENGLISH) AppLanguage.ARABIC else AppLanguage.ENGLISH
                        scope.launch { languageStore.setLanguage(next) }
                    },
                    onAuthSuccess = {
                        authViewModel.clearMessages()
                    },
                )
            } else {
                key(user.uid) {
                    AuthenticatedAppShell(
                        user = user,
                        language = language,
                        dailyGoal = dailyGoal,
                        strings = strings,
                        onLanguageChange = { next ->
                            scope.launch { languageStore.setLanguage(next) }
                        },
                        onDailyGoalChange = { mins ->
                            scope.launch { languageStore.setDailyGoal(mins) }
                        },
                        onSignOut = {
                            authViewModel.signOut()
                            performSignOut(
                                credentialManager = credentialManagerLazy.value,
                                scope = scope,
                            )
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AuthenticatedAppShell(
    user: FirebaseUser,
    language: AppLanguage,
    dailyGoal: Int,
    strings: AppStrings,
    onLanguageChange: (AppLanguage) -> Unit,
    onDailyGoalChange: (Int) -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val uid = user.uid
    val tutorViewModel: TutorViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repository = TutorRepository(db = db)
                TutorViewModel(
                    repository = repository,
                    aiService = FirebaseAiDiagnosticEngine(),
                    currentUserId = uid,
                    initialDisplayName = user.displayName ?: "Learner",
                    initialLanguage = language,
                    initialGoalMinutes = dailyGoal,
                )
            }
        },
    )

    val billingManager = remember(context) { BillingManager(context.applicationContext) }
    LaunchedEffect(billingManager) {
        kotlinx.coroutines.delay(500L)
        billingManager.startConnectionIfNeeded()
    }
    DisposableEffect(billingManager) {
        onDispose { billingManager.endConnection() }
    }
    val billingState by billingManager.state.collectAsStateWithLifecycle()

    val profileState by tutorViewModel.profileState.collectAsStateWithLifecycle()
    val sessionsState by tutorViewModel.sessionsState.collectAsStateWithLifecycle()
    val guidedSessionsState by tutorViewModel.guidedSessionsState.collectAsStateWithLifecycle()
    val skillsState by tutorViewModel.skillsState.collectAsStateWithLifecycle()
    val notesState by tutorViewModel.notesState.collectAsStateWithLifecycle()
    val draft by tutorViewModel.draft.collectAsStateWithLifecycle()
    val diagnosticState by tutorViewModel.diagnosticState.collectAsStateWithLifecycle()
    val sessionInteraction by tutorViewModel.sessionUi.collectAsStateWithLifecycle()
    val guidedDraft by tutorViewModel.guidedDraft.collectAsStateWithLifecycle()
    val guidedFlowState by tutorViewModel.guidedFlowState.collectAsStateWithLifecycle()
    val guidedUi by tutorViewModel.guidedUi.collectAsStateWithLifecycle()
    val solverStep by tutorViewModel.solverStep.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    val tabs = remember(strings) {
        listOf(
            TopLevelTab(ROUTE_DASHBOARD, strings.navDashboard, Icons.Rounded.Home, Icons.Outlined.Home, "nav_dashboard"),
            TopLevelTab(ROUTE_DIAGNOSE, strings.navDiagnose, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_diagnose"),
            TopLevelTab(ROUTE_GAP_MAP, strings.navGapMap, Icons.Rounded.Hub, Icons.Outlined.Hub, "nav_gap_map"),
            TopLevelTab(ROUTE_NOTEBOOK, strings.navNotebook, Icons.AutoMirrored.Rounded.MenuBook, Icons.AutoMirrored.Outlined.MenuBook, "nav_notebook"),
            TopLevelTab(ROUTE_DNA, strings.navDna, Icons.Rounded.Fingerprint, Icons.Outlined.Fingerprint, "nav_dna"),
            TopLevelTab(ROUTE_CHAT, if (strings.language == AppLanguage.ARABIC) "مساعد أليكس" else "AI Chat", Icons.Rounded.VoiceChat, Icons.Rounded.VoiceChat, "nav_chat"),
        )
    }

    val isTopLevelRoute = tabs.any { it.route == currentRoute }

    fun navigateToTab(route: String) {
        runCatching {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    fun safeNavigate(route: String) {
        if (route.isBlank()) return
        runCatching {
            navController.navigate(route) {
                launchSingleTop = true
            }
        }
    }

    fun safePopBackStack() {
        runCatching {
            if (navController.previousBackStackEntry != null) {
                navController.popBackStack()
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                if (isTopLevelRoute) {
                    Column {
                        TopAppBar(
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    ) {
                                        AsyncImage(
                                            model = R.drawable.ic_launcher_art,
                                            contentDescription = strings.appName,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(10.dp)),
                                            contentScale = ContentScale.Crop,
                                        )
                                    }
                                    Text(
                                        text = strings.appName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                            actions = {
                                Surface(
                                    onClick = { safeNavigate(ROUTE_SUBSCRIPTION) },
                                    shape = RoundedCornerShape(20.dp),
                                    color = if (billingState.hasActivePro) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.tertiaryContainer
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (billingState.hasActivePro) {
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                                        } else {
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)
                                        },
                                    ),
                                    modifier = Modifier.testTag("topbar_pro_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WorkspacePremium,
                                            contentDescription = strings.proNavBadge,
                                            tint = if (billingState.hasActivePro) {
                                                MaterialTheme.colorScheme.secondary
                                            } else {
                                                MaterialTheme.colorScheme.tertiary
                                            },
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Pro",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (billingState.hasActivePro) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            },
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = {
                                        val next = if (language == AppLanguage.ENGLISH) AppLanguage.ARABIC else AppLanguage.ENGLISH
                                        onLanguageChange(next)
                                        tutorViewModel.syncPreferences(next, dailyGoal)
                                    },
                                    modifier = Modifier.testTag("topbar_language_toggle"),
                                ) {
                                    Icon(Icons.Rounded.Language, contentDescription = strings.switchLanguageLabel, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.switchLanguageLabel, maxLines = 1, softWrap = false)
                                }
                                IconButton(
                                    onClick = { safeNavigate(ROUTE_SETTINGS) },
                                    modifier = Modifier.testTag("topbar_settings_button"),
                                ) {
                                    Icon(Icons.Rounded.Settings, contentDescription = strings.settingsTitle)
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            },
            bottomBar = {
                if (isTopLevelRoute && !useNavigationRail) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                if (isTopLevelRoute && useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        tabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_DASHBOARD,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(ROUTE_DASHBOARD) {
                        DashboardScreen(
                            strings = strings,
                            profileState = profileState,
                            sessionsState = sessionsState,
                            guidedSessionsState = guidedSessionsState,
                            skillsState = skillsState,
                            hasProAccess = billingState.hasActivePro,
                            onStartGuidedSolver = { safeNavigate(ROUTE_GUIDED_WORKSPACE) },
                            onTryGuidedSample = {
                                tutorViewModel.loadGuidedSampleQuestion(language)
                                safeNavigate(ROUTE_GUIDED_WORKSPACE)
                            },
                            onStartNewDiagnosis = { navigateToTab(ROUTE_DIAGNOSE) },
                            onTrySampleProblem = {
                                tutorViewModel.loadSampleProblem(language)
                                navigateToTab(ROUTE_DIAGNOSE)
                            },
                            onOpenGuidedSession = { sessionId ->
                                if (sessionId.isNotBlank()) {
                                    tutorViewModel.openGuidedSession(sessionId)
                                    safeNavigate("guided_session/${Uri.encode(sessionId)}")
                                }
                            },
                            onOpenSession = { sessionId ->
                                if (sessionId.isNotBlank()) {
                                    tutorViewModel.openSession(sessionId)
                                    safeNavigate("diagnosis_result/${Uri.encode(sessionId)}")
                                }
                            },
                            onOpenGapMap = { navigateToTab(ROUTE_GAP_MAP) },
                            onOpenSubscriptions = { safeNavigate(ROUTE_SUBSCRIPTION) },
                        )
                    }

                    composable(ROUTE_GUIDED_WORKSPACE) {
                        GuidedSolverWorkspaceScreen(
                            strings = strings,
                            draft = guidedDraft,
                            flowState = guidedFlowState,
                            onBack = { safePopBackStack() },
                            onSelectSubject = tutorViewModel::selectGuidedSubject,
                            onQuestionChange = tutorViewModel::updateGuidedQuestion,
                            onInsertMathSymbol = tutorViewModel::insertGuidedMathSymbol,
                            onAppendVoiceTranscript = tutorViewModel::appendGuidedVoiceTranscript,
                            onAttachmentsProcessing = tutorViewModel::setGuidedAttachmentsProcessing,
                            onAddAttachments = tutorViewModel::addGuidedAttachments,
                            onRotateAttachment = tutorViewModel::rotateGuidedAttachment,
                            onRemoveAttachment = tutorViewModel::removeGuidedAttachment,
                            onLoadSample = { tutorViewModel.loadGuidedSampleQuestion(language) },
                            onRunGuidedAnalysis = {
                                tutorViewModel.runGuidedAnalysis(language) { sessionId ->
                                    if (sessionId.isNotBlank()) {
                                        safeNavigate("guided_session/${Uri.encode(sessionId)}")
                                    }
                                }
                            },
                            onDismissError = tutorViewModel::dismissGuidedError,
                        )
                    }

                    composable(
                        route = ROUTE_GUIDED_SESSION,
                        arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                    ) { backEntry ->
                        val sessionId = backEntry.arguments?.getString("sessionId").orEmpty()
                        val guidedList = (guidedSessionsState as? DataUiState.Success)?.data.orEmpty()
                        val activeGuided = guidedList.firstOrNull { it.id == sessionId }

                        LaunchedEffect(
                            activeGuided?.id,
                            activeGuided?.completedStepsLog?.size,
                            activeGuided?.finalUnderstandingPassed,
                        ) {
                            tutorViewModel.syncSolverStepWithSession(activeGuided)
                        }

                        val guidedLoadError = (guidedSessionsState as? DataUiState.Error)?.message
                        GuidedSolverSessionScreen(
                            strings = strings,
                            session = activeGuided,
                            solverStep = solverStep,
                            interaction = guidedUi,
                            loadError = guidedLoadError,
                            onBack = { safePopBackStack() },
                            onSelectPhase = tutorViewModel::selectSolverStepPhase,
                            onPreviousStep = tutorViewModel::previousSolverStep,
                            onNextStep = tutorViewModel::advanceSolverStep,
                            onStepInputChange = tutorViewModel::updateGuidedStepInput,
                            onSubmitStep = { s, chosen -> tutorViewModel.submitGuidedStep(s, language, chosen) },
                            onReflectionChange = tutorViewModel::updateGuidedReflection,
                            onVerifyUnderstanding = { s -> tutorViewModel.submitGuidedUnderstanding(s, language) },
                            onSaveToNotebook = tutorViewModel::saveGuidedRuleToNotebook,
                            onDismissError = tutorViewModel::dismissGuidedSessionError,
                        )
                    }

                    composable(ROUTE_SUBSCRIPTION) {
                        SubscriptionScreen(
                            strings = strings,
                            billingState = billingState,
                            onBack = { safePopBackStack() },
                            onPurchaseProduct = { activity, productId ->
                                billingManager.launchSubscriptionPurchase(activity, productId)
                            },
                            onRestorePurchases = { billingManager.refreshPurchases(userInitiated = true) },
                            onDismissStatus = { billingManager.clearStatusMessage() },
                        )
                    }

                    composable(ROUTE_CHAT) {
                        AiChatScreen(
                            strings = strings,
                            viewModel = viewModel(),
                        )
                    }

                    composable(ROUTE_DIAGNOSE) {
                        DiagnosticWorkspaceScreen(
                            strings = strings,
                            draft = draft,
                            diagnosticState = diagnosticState,
                            onSelectSubject = tutorViewModel::selectSubject,
                            onOriginalQuestionChange = tutorViewModel::updateOriginalQuestion,
                            onStudentAttemptChange = tutorViewModel::updateStudentAttempt,
                            onAppendVoiceTranscript = tutorViewModel::appendVoiceTranscript,
                            onUndo = tutorViewModel::undoAttempt,
                            onRedo = tutorViewModel::redoAttempt,
                            onClearAttempt = tutorViewModel::clearAttempt,
                            onImageProcessing = tutorViewModel::setImageProcessing,
                            onImageReady = tutorViewModel::setAttachedImage,
                            onRunDiagnosis = {
                                tutorViewModel.runReverseDiagnosis(language) { sessionId ->
                                    if (sessionId.isNotBlank()) {
                                        safeNavigate("diagnosis_result/${Uri.encode(sessionId)}")
                                    }
                                }
                            },
                            onDismissError = tutorViewModel::dismissDiagnosticError,
                            onSwitchToGuidedSolver = {
                                if (draft.originalQuestion.isNotBlank()) {
                                    tutorViewModel.updateGuidedQuestion(draft.originalQuestion)
                                }
                                safeNavigate(ROUTE_GUIDED_WORKSPACE)
                            },
                        )
                    }

                    composable(
                        route = ROUTE_RESULT,
                        arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                    ) { backEntry ->
                        val sessionId = backEntry.arguments?.getString("sessionId").orEmpty()
                        val sessions = (sessionsState as? DataUiState.Success)?.data.orEmpty()
                        val activeSession = sessions.firstOrNull { it.id == sessionId }

                        val sessionLoadError = (sessionsState as? DataUiState.Error)?.message
                        DiagnosisResultScreen(
                            strings = strings,
                            session = activeSession,
                            interaction = sessionInteraction,
                            loadError = sessionLoadError,
                            onBack = { safePopBackStack() },
                            onPracticeAnswerChange = tutorViewModel::updatePracticeAnswer,
                            onPracticeReasoningChange = tutorViewModel::updatePracticeReasoning,
                            onRevealHint = tutorViewModel::revealNextHint,
                            onSubmitMicroPractice = { s -> tutorViewModel.submitMicroPractice(s, language) },
                            onRetryWorkChange = tutorViewModel::updateRetryWork,
                            onSubmitRetry = { s -> tutorViewModel.submitIndependentRetry(s, language) },
                            onSaveToNotebook = tutorViewModel::saveSessionToNotebook,
                        )
                    }

                    composable(ROUTE_GAP_MAP) {
                        KnowledgeGapMapScreen(
                            strings = strings,
                            skillsState = skillsState,
                            onPracticeSkill = { skillId ->
                                tutorViewModel.prefillForSkill(skillId, language)
                                navigateToTab(ROUTE_DIAGNOSE)
                            },
                        )
                    }

                    composable(ROUTE_NOTEBOOK) {
                        FormulaNotebookScreen(
                            strings = strings,
                            notesState = notesState,
                            onAddNote = tutorViewModel::addCustomNote,
                            onDeleteNote = tutorViewModel::deleteNote,
                        )
                    }

                    composable(ROUTE_DNA) {
                        LearningDnaScreen(
                            strings = strings,
                            profileState = profileState,
                            sessionsState = sessionsState,
                            skillsState = skillsState,
                            onPracticeSkill = { skillId ->
                                tutorViewModel.prefillForSkill(skillId, language)
                                navigateToTab(ROUTE_DIAGNOSE)
                            },
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            strings = strings,
                            currentLanguage = language,
                            dailyGoalMinutes = dailyGoal,
                            userEmail = user.email,
                            hasProAccess = billingState.hasActivePro,
                            onOpenSubscriptions = { safeNavigate(ROUTE_SUBSCRIPTION) },
                            onBack = { safePopBackStack() },
                            onLanguageChange = { next ->
                                onLanguageChange(next)
                                tutorViewModel.syncPreferences(next, dailyGoal)
                            },
                            onDailyGoalChange = { mins ->
                                onDailyGoalChange(mins)
                                tutorViewModel.syncPreferences(language, mins)
                            },
                            onResetData = tutorViewModel::resetLearningHistory,
                            onSignOut = onSignOut,
                        )
                    }
                }
            }
        }
    }
}
