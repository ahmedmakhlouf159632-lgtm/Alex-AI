package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiChatViewModel
import com.example.ai.ChatMessage
import com.example.auth.AuthFlowContainer
import com.example.auth.AuthRepository
import com.example.auth.AuthViewModel
import com.example.auth.GoogleSignInLauncher
import com.example.billing.BillingUiState
import com.example.data.DiagnosticSessionDoc
import com.example.data.FormulaNoteDoc
import com.example.data.GuidedSessionDoc
import com.example.data.SkillMasteryDoc
import com.example.data.UserProfileDoc
import com.example.i18n.AppLanguage
import com.example.i18n.ArabicStrings
import com.example.i18n.EnglishStrings
import com.example.ui.DataUiState
import com.example.ui.DiagnosticFlowState
import com.example.ui.GuidedDraftState
import com.example.ui.GuidedSessionInteractionState
import com.example.ui.SessionInteractionState
import com.example.ui.SolverStep
import com.example.ui.SolverStepPhase
import com.example.ui.WorkspaceDraftState
import com.example.ui.components.DailyStreakWidget
import com.example.ui.components.ProblemSolvingNavigationRail
import com.example.ui.components.computeActivityStreakDays
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DiagnosisResultScreen
import com.example.ui.screens.DiagnosticWorkspaceScreen
import com.example.ui.screens.FormulaNotebookScreen
import com.example.ui.screens.GuidedSolverSessionScreen
import com.example.ui.screens.GuidedSolverWorkspaceScreen
import com.example.ui.screens.LearningDnaScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SubscriptionScreen
import com.example.ui.theme.ReverseGapTheme
import com.example.util.ProcessedSolutionImage
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ComprehensiveClickAndLogicTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    private fun fakeProcessedImage(): ProcessedSolutionImage {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        return ProcessedSolutionImage(
            bitmap = bmp,
            compressedBytesCount = 4096,
            width = 64,
            height = 64,
            rotationDegrees = 0,
            sourceLabel = "Photo 1",
        )
    }

    private val baseProfile = UserProfileDoc(
        id = "u1",
        userId = "u1",
        displayName = "Alex Student",
        preferredLanguage = "en",
        dailyGoalMinutes = 10L,
        streakDays = 1L,
        knowledgePoints = 150L,
        repairedGapsCount = 3L,
    )

    private val sampleDiagSession = DiagnosticSessionDoc(
        id = "diag_clarify",
        userId = "u1",
        subject = "Algebra",
        topic = "Linear Distribution",
        language = "en",
        originalQuestion = "Simplify -2(x - 5) + 3x",
        studentAttempt = "-2x - 10 + 3x = x - 10",
        diagnosticStatus = "needs_clarification",
        confidenceLevel = "insufficient_evidence",
        clarificationRequest = "Please include the second line of your calculation.",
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
        relevantConcept = "Distributive Property",
        skillNodeId = "linear_equations",
        understandExplanation = "Find x such that twice (x + 3) equals 14.",
        givenInfo = "2(x + 3) = 14",
        whatIsAsked = "Value of x",
        approachName = "Isolate parenthesis first",
        approachWhy = "Dividing both sides by 2 keeps numbers small.",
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
    fun aiChatViewModelHistoryBuilderSanitizesAndMaintainsAlternation() {
        val raw = listOf(
            AiChatViewModel.createGreetingMessage(AppLanguage.ENGLISH), // synthetic -> excluded
            ChatMessage(sender = "model", text = "Orphan model message"), // leading model -> dropped
            ChatMessage(sender = "user", text = "Solve 2x = 10"),
            ChatMessage(sender = "user", text = "Followup duplicate user turn"), // consecutive same role -> collapsed
            ChatMessage(sender = "model", text = "Sorry, I encountered an error", isError = true), // error -> excluded
            ChatMessage(sender = "model", text = "   "), // blank -> excluded
            ChatMessage(sender = "model", text = "Divide both sides by 2 to get x = 5."),
            ChatMessage(sender = "user", text = "Thanks! Why?"),
        )

        val history = AiChatViewModel.buildValidChatHistory(raw)
        assertEquals(3, history.size)
        assertEquals("user", history[0].role)
        assertEquals("model", history[1].role)
        assertEquals("user", history[2].role)

        val vm = AiChatViewModel()
        assertEquals(1, vm.messages.value.size)
        assertTrue(vm.messages.value.first().isSyntheticGreeting)

        // Switching to Arabic updates the synthetic greeting in place
        vm.syncLanguage(AppLanguage.ARABIC)
        assertTrue(vm.messages.value.first().text.contains("أليكس"))

        // Blank prompt must be ignored and not append empty turns
        vm.sendMessage("    ", AppLanguage.ARABIC)
        assertEquals(1, vm.messages.value.size)

        vm.clearChat(AppLanguage.ENGLISH)
        assertEquals(1, vm.messages.value.size)
        assertTrue(vm.messages.value.first().text.contains("Alex AI Tutor"))
    }

    @Test
    fun dailyStreakCalculationAndGoalThresholdWorkProperly() {
        val noonCal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMillis = noonCal.timeInMillis

        fun daysAgoTimestamp(daysBack: Int): Timestamp {
            val c = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -daysBack)
            }
            return Timestamp(Date(c.timeInMillis))
        }

        // Fallback to profile streak if no timestamps exist
        assertEquals(2L, computeActivityStreakDays(emptyList(), emptyList(), profileStreakDays = 2L, nowMillis = nowMillis))

        // Consecutive 3-day streak ending today across both diagnostic and guided sessions
        val diagLogs = listOf(
            sampleDiagSession.copy(id = "d0", createdAt = daysAgoTimestamp(0)),
            sampleDiagSession.copy(id = "d2", createdAt = daysAgoTimestamp(2)),
        )
        val guidedLogs = listOf(
            sampleGuidedSession.copy(id = "g1", createdAt = daysAgoTimestamp(1)),
        )
        assertEquals(3L, computeActivityStreakDays(diagLogs, guidedLogs, profileStreakDays = 0L, nowMillis = nowMillis))

        // Continuing streak when active yesterday + 2 days ago, even before today's session starts
        val yesterdayStreak = listOf(
            sampleGuidedSession.copy(id = "g1", createdAt = daysAgoTimestamp(1)),
            sampleGuidedSession.copy(id = "g2", createdAt = daysAgoTimestamp(2)),
        )
        assertEquals(2L, computeActivityStreakDays(emptyList(), yesterdayStreak, profileStreakDays = 0L, nowMillis = nowMillis))

        // UI Check: 1 activity today (5 mins) out of 10-min goal shows Goal Pending + Start button
        val nowTs = Timestamp(Date(System.currentTimeMillis()))
        var guidedSessions by mutableStateOf(listOf(sampleGuidedSession.copy(createdAt = nowTs)))
        var ctaClicks = 0

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                DailyStreakWidget(
                    profile = baseProfile.copy(dailyGoalMinutes = 10L),
                    diagnosticSessions = emptyList(),
                    guidedSessions = guidedSessions,
                    strings = EnglishStrings,
                    onStartActivity = { ctaClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("Goal Pending").assertIsDisplayed()
        composeRule.onNodeWithText("5 / 10 mins").assertIsDisplayed()
        composeRule.onNodeWithTag("daily_streak_cta_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, ctaClicks)

        // Adding a second activity today reaches 10 / 10 mins -> Goal Met!
        guidedSessions = listOf(
            sampleGuidedSession.copy(id = "g1", createdAt = nowTs),
            sampleGuidedSession.copy(id = "g2", createdAt = nowTs),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Goal Met 🎉").assertIsDisplayed()
        composeRule.onNodeWithText("10 / 10 mins").assertIsDisplayed()
    }

    @Test
    fun authFlowBackHandlerRegisterToLoginAndErrorDismissWork() {
        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        val authVm = AuthViewModel(AuthRepository(db = db, auth = FirebaseAuth.getInstance()))
        val launcher: GoogleSignInLauncher = { _, _, _, _, onError ->
            onError("Credential error")
        }
        var backDispatcher: androidx.activity.OnBackPressedDispatcher? = null

        composeRule.setContent {
            backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            ReverseGapTheme(isArabic = false) {
                AuthFlowContainer(
                    authViewModel = authVm,
                    strings = EnglishStrings,
                    onToggleLanguage = {},
                    onAuthSuccess = {},
                    googleSignInLauncher = launcher,
                )
            }
        }

        // Trigger ErrorBanner on Welcome screen and dismiss it via Close icon
        composeRule.onNodeWithTag("google_sign_in_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Credential error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Dismiss").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Credential error").assertCountEquals(0)

        // Welcome -> Register -> "Already have an account?" -> Login -> Forgot Password -> system Back -> Login -> system Back -> Welcome
        composeRule.onNodeWithTag("navigate_to_register_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("navigate_to_login_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forgot_password_link").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forgot_email_input").assertIsDisplayed()

        composeRule.runOnUiThread { backDispatcher?.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("login_email_input").assertIsDisplayed()

        composeRule.runOnUiThread { backDispatcher?.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
    }

    @Test
    fun diagnosticWorkspaceAttachmentVoicePickersAndErrorDismissWork() {
        var diagState by mutableStateOf<DiagnosticFlowState>(DiagnosticFlowState.Error("Simulated analysis error"))
        var updatedImg by mutableStateOf<ProcessedSolutionImage?>(fakeProcessedImage())
        var rotatedOrClearedEvents = 0

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                DiagnosticWorkspaceScreen(
                    strings = EnglishStrings,
                    draft = WorkspaceDraftState(
                        originalQuestion = "2x + 3 = 7",
                        studentAttempt = "2x = 10",
                        attachedImage = updatedImg,
                    ),
                    diagnosticState = diagState,
                    onSelectSubject = {},
                    onOriginalQuestionChange = {},
                    onStudentAttemptChange = {},
                    onAppendVoiceTranscript = {},
                    onUndo = {},
                    onRedo = {},
                    onClearAttempt = {},
                    onImageProcessing = {},
                    onImageReady = {
                        updatedImg = it
                        rotatedOrClearedEvents++
                    },
                    onRunDiagnosis = {},
                    onDismissError = { diagState = DiagnosticFlowState.Idle },
                )
            }
        }

        // Dismiss ViewModel error banner
        composeRule.onNodeWithText("Simulated analysis error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Dismiss").performClick()
        composeRule.waitForIdle()
        assertEquals(DiagnosticFlowState.Idle, diagState)

        // Rotate and remove attached image
        composeRule.onNodeWithTag("rotate_image_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(updatedImg)
        composeRule.onNodeWithTag("remove_image_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNull(updatedImg)
        assertEquals(2, rotatedOrClearedEvents)

        // Photo Picker, Camera Permission/Capture, and Voice Explain dispatch system intents/requests without crashing
        composeRule.onNodeWithTag("pick_photo_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertNotNull(Shadows.shadowOf(context as Application).nextStartedActivity)

        composeRule.onNodeWithTag("capture_camera_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("voice_explain_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        val voiceIntent = Shadows.shadowOf(context as Application).nextStartedActivity
        assertNotNull(voiceIntent)
        assertEquals(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH, voiceIntent.action)
    }

    @Test
    fun diagnosisResultTtsHintsAndClarificationBannerWork() {
        var hintCount by mutableIntStateOf(0)

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                DiagnosisResultScreen(
                    strings = EnglishStrings,
                    session = sampleDiagSession,
                    interaction = SessionInteractionState(
                        activeSessionId = sampleDiagSession.id,
                        revealedHintLevel = hintCount,
                    ),
                    loadError = null,
                    onBack = {},
                    onPracticeAnswerChange = {},
                    onPracticeReasoningChange = {},
                    onRevealHint = { hintCount++ },
                    onSubmitMicroPractice = {},
                    onRetryWorkChange = {},
                    onSubmitRetry = {},
                    onSaveToNotebook = {},
                )
            }
        }

        // Clarification banner visible for needs_clarification status
        composeRule.onNodeWithText(sampleDiagSession.clarificationRequest).performScrollTo().assertIsDisplayed()

        // Clicking Read Aloud without ready TTS engine surfaces friendly inline notice instead of silent failure
        composeRule.onNodeWithTag("read_capsule_aloud_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Text-to-speech voice engine is unavailable on this device right now.")
            .performScrollTo()
            .assertIsDisplayed()

        // Progressive 3-level hints increment cleanly
        composeRule.onNodeWithTag("show_hint_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("show_hint_button").performClick()
        composeRule.onNodeWithTag("show_hint_button").performClick()
        composeRule.waitForIdle()
        assertEquals(3, hintCount)
    }

    @Test
    fun guidedWorkspaceAttachmentsCameraPdfSubjectRailAndVoiceClicksWork() {
        var selectedSubject by mutableStateOf("Auto-detect")
        var attachments by mutableStateOf(listOf(fakeProcessedImage()))
        var rotatedCount = 0
        var removedCount = 0

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                GuidedSolverWorkspaceScreen(
                    strings = EnglishStrings,
                    draft = GuidedDraftState(
                        selectedSubject = selectedSubject,
                        questionText = "Solve x^2 - 9 = 0",
                        attachments = attachments,
                    ),
                    flowState = DiagnosticFlowState.Idle,
                    onBack = {},
                    onSelectSubject = { selectedSubject = it },
                    onQuestionChange = {},
                    onInsertMathSymbol = {},
                    onAppendVoiceTranscript = {},
                    onAttachmentsProcessing = {},
                    onAddAttachments = {},
                    onRotateAttachment = { idx, rotated ->
                        attachments = attachments.toMutableList().also { it[idx] = rotated }
                        rotatedCount++
                    },
                    onRemoveAttachment = { idx ->
                        attachments = attachments.filterIndexed { i, _ -> i != idx }
                        removedCount++
                    },
                    onLoadSample = {},
                    onRunGuidedAnalysis = {},
                    onDismissError = {},
                )
            }
        }

        // Rail phases 0..3 update phase spotlight preview
        composeRule.onNodeWithTag("solver_rail_phase_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guided_phase_preview_card").performScrollTo().assertIsDisplayed()

        // Scroll back up to subject strip and click Mathematics + Physics chips
        composeRule.onNodeWithText(EnglishStrings.subjectLabel).performScrollTo()
        composeRule.onNodeWithTag("guided_subject_chip_Algebra").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("Algebra", selectedSubject)
        composeRule.onNodeWithTag("guided_subject_chip_Physics").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("Physics", selectedSubject)

        // Voice button dispatches RecognizerIntent cleanly
        composeRule.onNodeWithTag("guided_voice_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        val guidedVoiceIntent = Shadows.shadowOf(context as Application).nextStartedActivity
        assertNotNull(guidedVoiceIntent)
        assertEquals(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH, guidedVoiceIntent.action)

        // Attachment Rotate + Remove buttons
        composeRule.onNodeWithTag("guided_submit_button").performScrollTo()
        composeRule.onNodeWithTag("guided_rotate_attachment_0").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, rotatedCount)
        composeRule.onNodeWithTag("guided_remove_attachment_0").performScrollTo().assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(1, removedCount)
        assertTrue(attachments.isEmpty())

        // Camera tab -> Camera / Photos / PDF pickers
        composeRule.onNodeWithTag("guided_input_tab_camera").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guided_camera_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("guided_pick_photos_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("guided_pick_pdf_button").performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun guidedSessionProceedToVerifySecondChoiceAndOverviewWork() {
        var activePhase by mutableStateOf(SolverStepPhase.SOLVE)
        var submittedChoice = ""

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                GuidedSolverSessionScreen(
                    strings = EnglishStrings,
                    session = sampleGuidedSession,
                    solverStep = SolverStep(
                        sessionId = sampleGuidedSession.id,
                        stepNumber = 3,
                        phase = activePhase,
                        suggestedChoices = sampleGuidedSession.suggestedChoices,
                        userActionRequired = true,
                    ),
                    interaction = GuidedSessionInteractionState(
                        activeSessionId = sampleGuidedSession.id,
                        readyForFinalCheck = true,
                    ),
                    loadError = null,
                    onBack = {},
                    onSelectPhase = { _, phase -> activePhase = phase },
                    onPreviousStep = {},
                    onNextStep = {},
                    onStepInputChange = {},
                    onSubmitStep = { _, choice -> submittedChoice = choice.orEmpty() },
                    onReflectionChange = {},
                    onVerifyUnderstanding = {},
                    onSaveToNotebook = {},
                    onDismissError = {},
                )
            }
        }

        // Click second quick choice + Proceed to Verify button
        composeRule.onNodeWithTag("guided_choice_1").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Add 3 to both sides", submittedChoice)

        composeRule.onNodeWithTag("guided_proceed_to_verify_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(SolverStepPhase.VERIFY, activePhase)

        // Toggle Full Overview Mode to verify button switches to Focus Step Mode
        composeRule.onNodeWithTag("guided_toggle_overview_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(EnglishStrings.guidedFocusStepModeLabel).assertIsDisplayed()
    }

    @Test
    fun formulaNotebookSearchAndAddDialogConfirmSubmitNewNote() {
        var capturedSubject = ""
        var capturedTitle = ""
        var capturedSummary = ""
        var capturedExample = ""
        val notes = listOf(
            FormulaNoteDoc("n1", "u1", "Algebra", "Sign Rule", "(-a)(-b) = +ab", "-2(-3) = 6"),
            FormulaNoteDoc("n2", "u1", "Geometry", "Pythagorean Theorem", "a^2 + b^2 = c^2", "3^2 + 4^2 = 5^2"),
        )

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                FormulaNotebookScreen(
                    strings = EnglishStrings,
                    notesState = DataUiState.Success(notes),
                    onAddNote = { subj, title, summary, example, _ ->
                        capturedSubject = subj
                        capturedTitle = title
                        capturedSummary = summary
                        capturedExample = example
                    },
                    onDeleteNote = {},
                )
            }
        }

        // Filter down to Geometry only
        composeRule.onNodeWithTag("notebook_search_input").performTextInput("Pythagorean")
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Sign Rule").assertCountEquals(0)
        composeRule.onNodeWithText("Pythagorean Theorem").assertIsDisplayed()

        // Open Add Note dialog, fill inputs, Confirm
        composeRule.onNodeWithTag("add_notebook_note_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("note_dialog_title_input").performTextInput("Quadratic Formula")
        composeRule.onNodeWithTag("note_dialog_summary_input").performTextInput("Roots of ax^2 + bx + c = 0")
        composeRule.onNodeWithTag("note_dialog_example_input").performTextInput("x = (-b ± √(b² - 4ac)) / 2a")
        composeRule.onNodeWithTag("note_dialog_confirm_button").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals("Algebra", capturedSubject)
        assertEquals("Quadratic Formula", capturedTitle)
        assertEquals("Roots of ax^2 + bx + c = 0", capturedSummary)
        assertEquals("x = (-b ± √(b² - 4ac)) / 2a", capturedExample)
    }

    @Test
    fun learningDnaSharePassportDispatchesChooserIntent() {
        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                LearningDnaScreen(
                    strings = EnglishStrings,
                    profileState = DataUiState.Success(baseProfile),
                    sessionsState = DataUiState.Success(listOf(sampleDiagSession)),
                    skillsState = DataUiState.Success(listOf(sampleSkill)),
                    onPracticeSkill = {},
                )
            }
        }

        composeRule.onNodeWithTag("export_learning_passport_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        val launchedShare = Shadows.shadowOf(context as Application).nextStartedActivity
        assertNotNull(launchedShare)
        assertEquals(Intent.ACTION_CHOOSER, launchedShare.action)
    }

    @Test
    fun settingsRemainingLanguageGoalAndResetCancelClicksWork() {
        var chosenLang by mutableStateOf(AppLanguage.ARABIC)
        val selectedGoals = mutableListOf<Int>()
        var resetTriggered = false

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                SettingsScreen(
                    strings = EnglishStrings,
                    currentLanguage = chosenLang,
                    dailyGoalMinutes = 10,
                    userEmail = "student@example.com",
                    hasProAccess = true,
                    onOpenSubscriptions = {},
                    onBack = {},
                    onLanguageChange = { chosenLang = it },
                    onDailyGoalChange = { selectedGoals.add(it) },
                    onResetData = { resetTriggered = true },
                    onSignOut = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_lang_en").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_goal_5").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_goal_10").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_goal_30").performScrollTo().performClick()
        composeRule.onNodeWithTag("reset_learning_data_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("reset_cancel_button").performClick()
        composeRule.waitForIdle()

        assertEquals(AppLanguage.ENGLISH, chosenLang)
        assertEquals(listOf(5, 10, 30), selectedGoals)
        assertFalse(resetTriggered)
    }

    @Test
    fun subscriptionManagePlayIntentAndStatusDismissWork() {
        var statusDismissed = false

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                SubscriptionScreen(
                    strings = EnglishStrings,
                    billingState = BillingUiState(
                        isConnected = true,
                        statusMessage = "No active subscriptions found on this Google Play account.",
                    ),
                    onBack = {},
                    onPurchaseProduct = { _, _ -> },
                    onRestorePurchases = {},
                    onDismissStatus = { statusDismissed = true },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Dismiss").performClick()
        composeRule.waitForIdle()
        assertTrue(statusDismissed)

        composeRule.onNodeWithTag("manage_play_subscriptions_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        val manageIntent = Shadows.shadowOf(context as Application).nextStartedActivity
        assertNotNull(manageIntent)
        assertEquals(Intent.ACTION_VIEW, manageIntent.action)
        assertTrue(manageIntent.data.toString().contains("play.google.com/store/account/subscriptions"))
    }

    @Test
    fun aiChatArabicSyncClearAndEmptySendGuardWork() {
        val chatVm = AiChatViewModel()

        composeRule.setContent {
            ReverseGapTheme(isArabic = true) {
                AiChatScreen(
                    strings = ArabicStrings,
                    viewModel = chatVm,
                )
            }
        }

        composeRule.waitForIdle()
        // Switching language synced greeting to Arabic automatically
        assertTrue(chatVm.messages.value.first().text.contains("أليكس"))

        // Empty send must not append any user bubble
        composeRule.onNodeWithTag("chat_send_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, chatVm.messages.value.size)

        composeRule.onNodeWithTag("model_chip_hydrogen").performClick()
        composeRule.onNodeWithTag("chat_clear_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, chatVm.messages.value.size)
    }

    @Test
    @Config(qualifiers = "w840dp-h900dp")
    fun verticalNavigationRailAllPhaseClicksWork() {
        var selectedPhase by mutableStateOf(SolverStepPhase.UNDERSTAND)

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                ProblemSolvingNavigationRail(
                    strings = EnglishStrings,
                    activePhase = selectedPhase,
                    completedPhases = setOf(SolverStepPhase.UNDERSTAND),
                    userActionRequired = true,
                    isVertical = true,
                    onSelectPhase = { selectedPhase = it },
                )
            }
        }

        composeRule.onNodeWithTag("solver_rail_phase_0").performClick()
        composeRule.onNodeWithTag("solver_rail_phase_1").performClick()
        composeRule.onNodeWithTag("solver_rail_phase_2").performClick()
        composeRule.onNodeWithTag("solver_rail_phase_3").performClick()
        composeRule.waitForIdle()
        assertEquals(SolverStepPhase.VERIFY, selectedPhase)
    }

    @Test
    @Config(qualifiers = "w840dp-h900dp")
    fun wideDashboardBothInsightCardsTriggerGapMap() {
        var gapMapClicks = 0

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                DashboardScreen(
                    strings = EnglishStrings,
                    profileState = DataUiState.Success(baseProfile),
                    sessionsState = DataUiState.Success(listOf(sampleDiagSession)),
                    guidedSessionsState = DataUiState.Success(listOf(sampleGuidedSession)),
                    skillsState = DataUiState.Success(listOf(sampleSkill)),
                    hasProAccess = false,
                    onStartGuidedSolver = {},
                    onTryGuidedSample = {},
                    onStartNewDiagnosis = {},
                    onTrySampleProblem = {},
                    onOpenGuidedSession = {},
                    onOpenSession = {},
                    onOpenGapMap = { gapMapClicks++ },
                    onOpenSubscriptions = {},
                )
            }
        }

        val list = composeRule.onNode(hasScrollToNodeAction())
        list.performScrollToNode(hasTestTag("dashboard_repaired_insight_card"))
        composeRule.onNodeWithTag("dashboard_repaired_insight_card").performClick()
        list.performScrollToNode(hasTestTag("dashboard_struggle_insight_card"))
        composeRule.onNodeWithTag("dashboard_struggle_insight_card").performClick()
        composeRule.waitForIdle()
        assertEquals(2, gapMapClicks)
    }
}
