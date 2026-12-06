package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.ai.AiChatViewModel
import com.example.ai.TutorChatModel
import com.example.billing.BillingUiState
import com.example.billing.SubscriptionCatalog
import com.example.data.DiagnosticSessionDoc
import com.example.data.FormulaNoteDoc
import com.example.data.GuidedSessionDoc
import com.example.data.SkillMasteryDoc
import com.example.data.UserProfileDoc
import com.example.i18n.AppLanguage
import com.example.i18n.EnglishStrings
import com.example.ui.DataUiState
import com.example.ui.DiagnosticFlowState
import com.example.ui.GuidedDraftState
import com.example.ui.GuidedSessionInteractionState
import com.example.ui.SessionInteractionState
import com.example.ui.SolverStep
import com.example.ui.SolverStepPhase
import com.example.ui.WorkspaceDraftState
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AllScreensClickTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleProfile = UserProfileDoc(
        id = "u1",
        userId = "u1",
        displayName = "Alex Learner",
        preferredLanguage = "en",
        dailyGoalMinutes = 10L,
        streakDays = 3L,
        knowledgePoints = 120L,
        repairedGapsCount = 2L,
    )

    private val sampleDiagSession = DiagnosticSessionDoc(
        id = "diag_1",
        userId = "u1",
        subject = "Algebra",
        language = "en",
        originalQuestion = "Simplify -2(x - 5) + 3x",
        studentAttempt = "-2x - 10 + 3x = x - 10",
        diagnosticStatus = "diagnosed",
        confidenceLevel = "high",
        foundationalRule = "Negative Sign Distribution",
        skillNodeId = "negative_sign_distribution",
        suspectedDivergenceStep = "-2(x - 5) -> -2x - 10",
        exactStudentEvidence = "Distributed -2 to -5 as -10 instead of +10.",
        whatDidCorrectly = "Combined -2x + 3x = x accurately.",
        reverseCauseExplanation = "Missed multiplying two negatives makes a positive.",
        downstreamEffects = "Constant term shifted by -20.",
        rescueCapsuleExplanation = "Recall: (-a) * (-b) = +ab.",
        workedMiniExample = "-3(y - 4) = -3y + 12",
        microPracticeQuestion = "Expand -4(m - 2)",
        practiceHint = "Multiply -4 by -2 carefully.",
        nextStudentAction = "Answer the micro-practice check below.",
        practicePassed = false,
        retryCompleted = false,
    )

    private val sampleGuidedSession = GuidedSessionDoc(
        id = "guided_1",
        userId = "u1",
        subject = "Algebra",
        detectedSubject = "Algebra",
        language = "en",
        originalQuestion = "Solve 2(x + 3) = 14",
        relevantConcept = "Distributive Property & Linear Balancing",
        skillNodeId = "linear_equations",
        understandExplanation = "Find x such that twice (x + 3) equals 14.",
        givenInfo = "2(x + 3) = 14",
        whatIsAsked = "Value of x",
        approachName = "Isolate parenthesis first or distribute",
        approachWhy = "Dividing both sides by 2 avoids extra arithmetic.",
        firstStepPrompt = "Divide both sides by 2: x + 3 = 7",
        nextStudentPrompt = "What operation isolates x?",
        suggestedChoices = listOf("Subtract 3 from both sides", "Add 3 to both sides"),
        currentStepIndex = 3L,
        completedStepsLog = listOf("Understand", "Approach"),
        understandingEvaluationPrompt = "Explain why inverse operations keep equality balanced.",
        guidedStatus = "active",
    )

    private val sampleSkill = SkillMasteryDoc(
        id = "negative_sign_distribution",
        userId = "u1",
        skillId = "negative_sign_distribution",
        skillTitleEn = "Negative Sign Distribution",
        skillTitleAr = "توزيع الإشارة السالبة",
        subject = "Algebra",
        masteryState = "needs_practice",
        gapsObservedCount = 2L,
        successfulRepairsCount = 1L,
        lastEvidenceSummary = "-2(x - 5) sign slip",
    )

    @Test
    fun dashboardAndDailyStreakClicksTriggerExpectedCallbacks() {
        var guidedClicked = 0
        var guidedSampleClicked = 0
        var diagClicked = 0
        var diagSampleClicked = 0
        var proClicked = 0
        var openedGuidedId: String? = null
        var openedDiagId: String? = null
        var gapMapClicked = 0

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                DashboardScreen(
                    strings = EnglishStrings,
                    profileState = DataUiState.Success(sampleProfile),
                    sessionsState = DataUiState.Success(listOf(sampleDiagSession)),
                    guidedSessionsState = DataUiState.Success(listOf(sampleGuidedSession)),
                    skillsState = DataUiState.Success(listOf(sampleSkill)),
                    hasProAccess = false,
                    onStartGuidedSolver = { guidedClicked++ },
                    onTryGuidedSample = { guidedSampleClicked++ },
                    onStartNewDiagnosis = { diagClicked++ },
                    onTrySampleProblem = { diagSampleClicked++ },
                    onOpenGuidedSession = { openedGuidedId = it },
                    onOpenSession = { openedDiagId = it },
                    onOpenGapMap = { gapMapClicked++ },
                    onOpenSubscriptions = { proClicked++ },
                )
            }
        }

        val dashboardList = composeRule.onNode(hasScrollToNodeAction())
        // Daily Streak CTA button
        dashboardList.performScrollToNode(hasTestTag("daily_streak_cta_button"))
        composeRule.onNodeWithTag("daily_streak_cta_button").performClick()
        // Mode A cards
        dashboardList.performScrollToNode(hasTestTag("dashboard_start_guided_button"))
        composeRule.onNodeWithTag("dashboard_start_guided_button").performClick()
        dashboardList.performScrollToNode(hasTestTag("dashboard_guided_sample_button"))
        composeRule.onNodeWithTag("dashboard_guided_sample_button").performClick()
        // Mode B cards
        dashboardList.performScrollToNode(hasTestTag("dashboard_start_diagnosis_button"))
        composeRule.onNodeWithTag("dashboard_start_diagnosis_button").performClick()
        dashboardList.performScrollToNode(hasTestTag("dashboard_try_sample_button"))
        composeRule.onNodeWithTag("dashboard_try_sample_button").performClick()
        // Pro Banner
        dashboardList.performScrollToNode(hasTestTag("dashboard_pro_banner"))
        composeRule.onNodeWithTag("dashboard_pro_banner").performClick()
        // Insight Card
        dashboardList.performScrollToNode(hasText(EnglishStrings.whatStillStruggle))
        composeRule.onNodeWithText(EnglishStrings.whatStillStruggle).performClick()
        // Pending Session
        dashboardList.performScrollToNode(hasTestTag("pending_session_card"))
        composeRule.onNodeWithTag("pending_session_card").performClick()
        // Guided & Diagnostic history cards
        dashboardList.performScrollToNode(hasTestTag("guided_session_card_guided_1"))
        composeRule.onNodeWithTag("guided_session_card_guided_1").performClick()
        dashboardList.performScrollToNode(hasTestTag("session_card_diag_1"))
        composeRule.onNodeWithTag("session_card_diag_1").performClick()

        composeRule.waitForIdle()

        assertEquals(2, guidedClicked) // Daily streak CTA + Guided button
        assertEquals(1, guidedSampleClicked)
        assertEquals(1, diagClicked)
        assertEquals(1, diagSampleClicked)
        assertEquals(1, proClicked)
        assertEquals(1, gapMapClicked)
        assertEquals("guided_1", openedGuidedId)
        assertEquals("diag_1", openedDiagId)
    }

    @Test
    fun diagnosticWorkspaceClicksWorkProperly() {
        var switchedToGuided = false
        var selectedSubject = "Auto-detect"
        var draftState by mutableStateOf(
            WorkspaceDraftState(
                originalQuestion = "2x + 4 = 10",
                studentAttempt = "2x = 14",
                undoStack = listOf("2x"),
                redoStack = listOf("2x = 14 -> x = 7"),
            )
        )
        var undoClicked = false
        var redoClicked = false
        var clearClicked = false
        var diagnoseClicked = false

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                DiagnosticWorkspaceScreen(
                    strings = EnglishStrings,
                    draft = draftState,
                    diagnosticState = DiagnosticFlowState.Idle,
                    onSelectSubject = {
                        selectedSubject = it
                        draftState = draftState.copy(selectedSubject = it)
                    },
                    onOriginalQuestionChange = { draftState = draftState.copy(originalQuestion = it) },
                    onStudentAttemptChange = { draftState = draftState.copy(studentAttempt = it) },
                    onAppendVoiceTranscript = {},
                    onUndo = { undoClicked = true },
                    onRedo = { redoClicked = true },
                    onClearAttempt = { clearClicked = true },
                    onImageProcessing = {},
                    onImageReady = {},
                    onRunDiagnosis = { diagnoseClicked = true },
                    onDismissError = {},
                    onSwitchToGuidedSolver = { switchedToGuided = true },
                )
            }
        }

        composeRule.onNodeWithTag("switch_to_guided_button").performClick()
        composeRule.onNodeWithTag("subject_chip_Algebra").performScrollTo().performClick()
        composeRule.onNodeWithTag("attempt_undo_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("attempt_redo_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("attempt_clear_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("diagnose_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(switchedToGuided)
        assertEquals("Algebra", selectedSubject)
        assertTrue(undoClicked)
        assertTrue(redoClicked)
        assertTrue(clearClicked)
        assertTrue(diagnoseClicked)
    }

    @Test
    fun diagnosisResultAllButtonsRespondToClicks() {
        var backClicked = false
        var hintRevealed = 0
        var microSubmitted = false
        var retrySubmitted = false
        var savedNote = false
        var sessionState by mutableStateOf(sampleDiagSession.copy(practicePassed = false))

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                DiagnosisResultScreen(
                    strings = EnglishStrings,
                    session = sessionState,
                    interaction = SessionInteractionState(
                        activeSessionId = sessionState.id,
                        practiceAnswer = "-4m + 8",
                        retryWork = "-2x + 10 + 3x = x + 10",
                    ),
                    loadError = null,
                    onBack = { backClicked = true },
                    onPracticeAnswerChange = {},
                    onPracticeReasoningChange = {},
                    onRevealHint = { hintRevealed++ },
                    onSubmitMicroPractice = { microSubmitted = true },
                    onRetryWorkChange = {},
                    onSubmitRetry = { retrySubmitted = true },
                    onSaveToNotebook = { savedNote = true },
                )
            }
        }

        composeRule.onNodeWithTag("save_to_notebook_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("show_hint_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("check_understanding_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Unlock independent retry phase
        sessionState = sampleDiagSession.copy(practicePassed = true)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("submit_retry_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("result_back_button").performClick()
        composeRule.waitForIdle()

        assertTrue(savedNote)
        assertEquals(1, hintRevealed)
        assertTrue(microSubmitted)
        assertTrue(retrySubmitted)
        assertTrue(backClicked)
    }

    @Test
    fun guidedWorkspaceAndSessionClicksWorkEndToEnd() {
        var backClicked = false
        var sampleClicked = false
        var runClicked = false
        var insertedSymbol = ""

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                GuidedSolverWorkspaceScreen(
                    strings = EnglishStrings,
                    draft = GuidedDraftState(selectedSubject = "Algebra", questionText = "Solve x+2=5"),
                    flowState = DiagnosticFlowState.Idle,
                    onBack = { backClicked = true },
                    onSelectSubject = {},
                    onQuestionChange = {},
                    onInsertMathSymbol = { insertedSymbol = it },
                    onAppendVoiceTranscript = {},
                    onAttachmentsProcessing = {},
                    onAddAttachments = {},
                    onRotateAttachment = { _, _ -> },
                    onRemoveAttachment = {},
                    onLoadSample = { sampleClicked = true },
                    onRunGuidedAnalysis = { runClicked = true },
                    onDismissError = {},
                )
            }
        }

        composeRule.onNodeWithTag("guided_sample_button").performClick()
        composeRule.onNodeWithTag("guided_input_tab_camera").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guided_input_tab_text").performClick()
        composeRule.waitForIdle()
        // Scroll vertical parent into view of the text tab controls, then scroll horizontal chip row to "√"
        composeRule.onNodeWithTag("guided_voice_button").performScrollTo()
        composeRule.onNodeWithText("√").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(EnglishStrings.modeAButton).performScrollTo().performClick()
        composeRule.onNodeWithTag("guided_workspace_back_button").performClick()
        composeRule.waitForIdle()

        assertTrue(sampleClicked)
        assertEquals("√", insertedSymbol)
        assertTrue(runClicked)
        assertTrue(backClicked)
    }

    @Test
    fun guidedSessionScreenAllStepNavigationAndChoiceClicksWork() {
        var activePhase by mutableStateOf(SolverStepPhase.SOLVE)
        val submittedChoices = mutableListOf<String?>()
        var prevCount = 0
        var nextCount = 0
        var savedCount = 0
        var backCount = 0

        var sessionState by mutableStateOf(sampleGuidedSession)
        var verifyClicked = 0

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                GuidedSolverSessionScreen(
                    strings = EnglishStrings,
                    session = sessionState,
                    solverStep = SolverStep(
                        sessionId = sessionState.id,
                        stepNumber = 3,
                        phase = activePhase,
                        suggestedChoices = sessionState.suggestedChoices,
                        userActionRequired = true,
                    ),
                    interaction = GuidedSessionInteractionState(
                        activeSessionId = sessionState.id,
                        stepInput = "x = 4",
                        readyForFinalCheck = true,
                        reflectionInput = "Divide both sides then subtract 3",
                    ),
                    loadError = null,
                    onBack = { backCount++ },
                    onSelectPhase = { _, phase -> activePhase = phase },
                    onPreviousStep = { prevCount++ },
                    onNextStep = { nextCount++ },
                    onStepInputChange = {},
                    onSubmitStep = { _, c ->
                        submittedChoices.add(c)
                    },
                    onReflectionChange = {},
                    onVerifyUnderstanding = { verifyClicked++ },
                    onSaveToNotebook = { savedCount++ },
                    onDismissError = {},
                )
            }
        }

        composeRule.onNodeWithTag("guided_choice_0").performScrollTo().performClick()
        composeRule.onNodeWithTag("guided_submit_step_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("guided_nav_prev_button").performClick()
        composeRule.onNodeWithTag("guided_nav_next_button").performClick()
        // Move to VERIFY phase, test verify button, then mark completed and test save note button
        composeRule.onNodeWithTag("solver_rail_phase_3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guided_verify_understanding_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        sessionState = sampleGuidedSession.copy(
            finalUnderstandingPassed = true,
            guidedStatus = "completed",
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guided_save_note_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("guided_toggle_overview_button").performClick()
        composeRule.onNodeWithTag("guided_session_back_button").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf("Subtract 3 from both sides", null), submittedChoices)
        assertEquals(1, prevCount)
        assertEquals(1, nextCount)
        assertEquals(1, verifyClicked)
        assertEquals(1, savedCount)
        assertEquals(1, backCount)
    }

    @Test
    fun gapMapNotebookDnaSettingsSubscriptionAndChatClicksWork() {
        // 1. Gap Map + Practice Skill click
        var practicedSkill: String? = null
        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                KnowledgeGapMapScreen(
                    strings = EnglishStrings,
                    skillsState = DataUiState.Success(listOf(sampleSkill)),
                    onPracticeSkill = { practicedSkill = it },
                )
            }
        }
        composeRule.onNodeWithText("Algebra").performClick()
        composeRule.onNodeWithTag("gap_node_negative_sign_distribution").performScrollTo().performClick()
        composeRule.onNodeWithTag("practice_selected_skill_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("negative_sign_distribution", practicedSkill)
    }

    @Test
    fun notebookFabAndDeleteClicksWork() {
        var addedTitle = ""
        var deletedId = ""
        val notes = listOf(
            FormulaNoteDoc(
                id = "note_1",
                userId = "u1",
                subject = "Algebra",
                ruleTitle = "Sign Distribution",
                ruleSummary = "(-a)(-b) = +ab",
                workedExample = "-2(x-3) = -2x+6",
            )
        )
        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                FormulaNotebookScreen(
                    strings = EnglishStrings,
                    notesState = DataUiState.Success(notes),
                    onAddNote = { _, title, _, _, _ -> addedTitle = title },
                    onDeleteNote = { deletedId = it },
                )
            }
        }

        composeRule.onNodeWithTag("delete_note_note_1").performClick()
        composeRule.onNodeWithTag("add_notebook_note_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(EnglishStrings.cancelLabel).performClick()
        composeRule.waitForIdle()
        assertEquals("note_1", deletedId)
        assertEquals("", addedTitle)
    }

    @Test
    fun learningDnaScreenPracticeSkillClickWorks() {
        var practicedSkillId: String? = null
        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                LearningDnaScreen(
                    strings = EnglishStrings,
                    profileState = DataUiState.Success(sampleProfile),
                    sessionsState = DataUiState.Success(listOf(sampleDiagSession)),
                    skillsState = DataUiState.Success(listOf(sampleSkill)),
                    onPracticeSkill = { practicedSkillId = it },
                )
            }
        }

        composeRule.onNodeWithText(EnglishStrings.navDiagnose).performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("negative_sign_distribution", practicedSkillId)
        composeRule.onNodeWithTag("export_learning_passport_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun learningDnaAndSettingsAllButtonsWork() {
        var backClicked = false
        var subsClicked = false
        var chosenLang: AppLanguage? = null
        var chosenGoal: Int? = null
        var resetConfirmed = false
        var signedOut = false

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                SettingsScreen(
                    strings = EnglishStrings,
                    currentLanguage = AppLanguage.ENGLISH,
                    dailyGoalMinutes = 10,
                    userEmail = "student@example.com",
                    hasProAccess = false,
                    onOpenSubscriptions = { subsClicked = true },
                    onBack = { backClicked = true },
                    onLanguageChange = { chosenLang = it },
                    onDailyGoalChange = { chosenGoal = it },
                    onResetData = { resetConfirmed = true },
                    onSignOut = { signedOut = true },
                )
            }
        }

        composeRule.onNodeWithTag("settings_open_subscriptions_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_lang_ar").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_goal_20").performScrollTo().performClick()
        composeRule.onNodeWithTag("reset_learning_data_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(EnglishStrings.confirmLabel).performClick()
        composeRule.onNodeWithTag("sign_out_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_back_button").performClick()
        composeRule.waitForIdle()

        assertTrue(subsClicked)
        assertEquals(AppLanguage.ARABIC, chosenLang)
        assertEquals(20, chosenGoal)
        assertTrue(resetConfirmed)
        assertTrue(signedOut)
        assertTrue(backClicked)
    }

    @Test
    fun subscriptionScreenAndAiChatScreenClicksWork() {
        var backClicked = false
        val purchasedIds = mutableListOf<String>()
        var restoreClicked = false

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                SubscriptionScreen(
                    strings = EnglishStrings,
                    billingState = BillingUiState(isConnected = true),
                    onBack = { backClicked = true },
                    onPurchaseProduct = { _, id -> purchasedIds.add(id) },
                    onRestorePurchases = { restoreClicked = true },
                )
            }
        }

        composeRule.onNodeWithTag("subscribe_${SubscriptionCatalog.PRODUCT_PRO_MONTHLY}").performScrollTo().performClick()
        composeRule.onNodeWithTag("subscribe_${SubscriptionCatalog.PRODUCT_PRO_ANNUAL}").performScrollTo().performClick()
        composeRule.onNodeWithTag("subscribe_${SubscriptionCatalog.PRODUCT_EDUCATOR_MONTHLY}").performScrollTo().performClick()
        composeRule.onNodeWithTag("restore_purchases_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("subscription_back_button").performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf(
                SubscriptionCatalog.PRODUCT_PRO_MONTHLY,
                SubscriptionCatalog.PRODUCT_PRO_ANNUAL,
                SubscriptionCatalog.PRODUCT_EDUCATOR_MONTHLY,
            ),
            purchasedIds,
        )
        assertTrue(restoreClicked)
        assertTrue(backClicked)
    }

    @Test
    fun aiChatModelSelectorChipsUpdateSelectedModel() {
        val chatVm = AiChatViewModel()
        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                AiChatScreen(
                    strings = EnglishStrings,
                    viewModel = chatVm,
                )
            }
        }

        composeRule.onNodeWithTag("model_chip_carbon").performClick()
        composeRule.waitForIdle()
        assertEquals(TutorChatModel.CARBON, chatVm.selectedModel.value)

        composeRule.onNodeWithTag("model_chip_neon").performClick()
        composeRule.waitForIdle()
        assertEquals(TutorChatModel.NEON, chatVm.selectedModel.value)

        composeRule.onNodeWithTag("model_chip_flash_lite").performClick()
        composeRule.waitForIdle()
        assertEquals(TutorChatModel.FLASH_LITE, chatVm.selectedModel.value)

        composeRule.onNodeWithTag("chat_input_field").performTextInput("What is -2 * -5?")
        composeRule.onNodeWithTag("chat_send_button").assertIsEnabled()
    }
}
