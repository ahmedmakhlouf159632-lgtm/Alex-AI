package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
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
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.performSignOut
import com.example.billing.BillingManager
import com.example.data.TutorRepository
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.i18n.LanguageStore
import com.example.i18n.stringsFor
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
import com.example.ui.screens.WelcomeAuthScreen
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
        lazy(LazyThreadSafetyMode.NONE) { CredentialManager.create(context) }
    }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(400L)
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManagerLazy.value,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope,
        )
    }

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val layoutDir = if (language == AppLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        ReverseGapTheme(isArabic = language == AppLanguage.ARABIC) {
            val user = currentUser
            if (user == null) {
                WelcomeAuthScreen(
                    strings = strings,
                    onToggleLanguage = {
                        val next = if (language == AppLanguage.ENGLISH) AppLanguage.ARABIC else AppLanguage.ENGLISH
                        scope.launch { languageStore.setLanguage(next) }
                    },
                    onAuthSuccess = {},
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

@OptIn(ExperimentalMaterial3Api::class)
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

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    val tabs = remember(strings) {
        listOf(
            TopLevelTab(ROUTE_DASHBOARD, strings.navDashboard, Icons.Rounded.Home, Icons.Outlined.Home, "nav_dashboard"),
            TopLevelTab(ROUTE_DIAGNOSE, strings.navDiagnose, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_diagnose"),
            TopLevelTab(ROUTE_GAP_MAP, strings.navGapMap, Icons.Rounded.Hub, Icons.Outlined.Hub, "nav_gap_map"),
            TopLevelTab(ROUTE_NOTEBOOK, strings.navNotebook, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook, "nav_notebook"),
            TopLevelTab(ROUTE_DNA, strings.navDna, Icons.Rounded.Fingerprint, Icons.Outlined.Fingerprint, "nav_dna"),
        )
    }

    val isTopLevelRoute = tabs.any { it.route == currentRoute }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 700.dp

        Scaffold(
            topBar = {
                if (isTopLevelRoute) {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AsyncImage(
                                    model = R.drawable.ic_launcher_art,
                                    contentDescription = strings.appName,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                                Text(
                                    text = strings.appName,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { navController.navigate(ROUTE_SUBSCRIPTION) },
                                modifier = Modifier.testTag("topbar_pro_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = strings.proNavBadge,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                )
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
                                Text(strings.switchLanguageLabel)
                            }
                            IconButton(
                                onClick = { navController.navigate(ROUTE_SETTINGS) },
                                modifier = Modifier.testTag("topbar_settings_button"),
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = strings.settingsTitle)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                }
            },
            bottomBar = {
                if (isTopLevelRoute && !useNavigationRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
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
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (isTopLevelRoute && useNavigationRail) {
                    NavigationRail {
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
                                label = { Text(tab.label, maxLines = 1) },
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
                            onStartGuidedSolver = { navController.navigate(ROUTE_GUIDED_WORKSPACE) },
                            onTryGuidedSample = {
                                tutorViewModel.loadGuidedSampleQuestion(language)
                                navController.navigate(ROUTE_GUIDED_WORKSPACE)
                            },
                            onStartNewDiagnosis = { navigateToTab(ROUTE_DIAGNOSE) },
                            onTrySampleProblem = {
                                tutorViewModel.loadSampleProblem(language)
                                navigateToTab(ROUTE_DIAGNOSE)
                            },
                            onOpenGuidedSession = { sessionId ->
                                tutorViewModel.openGuidedSession(sessionId)
                                navController.navigate("guided_session/$sessionId")
                            },
                            onOpenSession = { sessionId ->
                                tutorViewModel.openSession(sessionId)
                                navController.navigate("diagnosis_result/$sessionId")
                            },
                            onOpenGapMap = { navigateToTab(ROUTE_GAP_MAP) },
                            onOpenSubscriptions = { navController.navigate(ROUTE_SUBSCRIPTION) },
                        )
                    }

                    composable(ROUTE_GUIDED_WORKSPACE) {
                        GuidedSolverWorkspaceScreen(
                            strings = strings,
                            draft = guidedDraft,
                            flowState = guidedFlowState,
                            onBack = { navController.popBackStack() },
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
                                    navController.navigate("guided_session/$sessionId")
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

                        GuidedSolverSessionScreen(
                            strings = strings,
                            session = activeGuided,
                            interaction = guidedUi,
                            onBack = { navController.popBackStack() },
                            onStepInputChange = tutorViewModel::updateGuidedStepInput,
                            onSubmitStep = { s, chosen -> tutorViewModel.submitGuidedStep(s, language, chosen) },
                            onReflectionChange = tutorViewModel::updateGuidedReflection,
                            onVerifyUnderstanding = { s -> tutorViewModel.submitGuidedUnderstanding(s, language) },
                            onSaveToNotebook = tutorViewModel::saveGuidedRuleToNotebook,
                        )
                    }

                    composable(ROUTE_SUBSCRIPTION) {
                        SubscriptionScreen(
                            strings = strings,
                            billingState = billingState,
                            onBack = { navController.popBackStack() },
                            onPurchaseProduct = { activity, productId ->
                                billingManager.launchSubscriptionPurchase(activity, productId)
                            },
                            onRestorePurchases = { billingManager.refreshPurchases() },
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
                                    navController.navigate("diagnosis_result/$sessionId")
                                }
                            },
                            onDismissError = tutorViewModel::dismissDiagnosticError,
                        )
                    }

                    composable(
                        route = ROUTE_RESULT,
                        arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                    ) { backEntry ->
                        val sessionId = backEntry.arguments?.getString("sessionId").orEmpty()
                        val sessions = (sessionsState as? DataUiState.Success)?.data.orEmpty()
                        val activeSession = sessions.firstOrNull { it.id == sessionId }

                        DiagnosisResultScreen(
                            strings = strings,
                            session = activeSession,
                            interaction = sessionInteraction,
                            onBack = { navController.popBackStack() },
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
                            onOpenSubscriptions = { navController.navigate(ROUTE_SUBSCRIPTION) },
                            onBack = { navController.popBackStack() },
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
