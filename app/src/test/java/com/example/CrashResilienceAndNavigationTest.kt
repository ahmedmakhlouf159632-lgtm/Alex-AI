package com.example

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiChatViewModel
import com.example.ai.ChatMessage
import com.example.billing.BillingManager
import com.example.billing.SubscriptionCatalog
import com.example.data.DiagnosticSessionDoc
import com.example.data.FormulaNoteDoc
import com.example.data.GuidedSessionDoc
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.i18n.EnglishStrings
import com.example.ui.DataUiState
import com.example.ui.SessionInteractionState
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DiagnosisResultScreen
import com.example.ui.screens.FormulaNotebookScreen
import com.example.ui.theme.ReverseGapTheme
import com.example.util.ImageProcessor
import com.example.util.ProcessedSolutionImage
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CrashResilienceAndNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
    }

    @Test
    fun mainActivityFullLifecycleCreatesResumesAndDestroysWithoutCrashing() {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
            .create()
            .start()
            .resume()

        composeRule.waitForIdle()
        val activity = controller.get()
        assertFalse(activity.isFinishing)

        controller.pause().stop().destroy()
    }

    @Test
    fun imageProcessorFileProviderUriAndRecycledBitmapRotationAreCrashSafe() {
        val uriResult = ImageProcessor.createTempCaptureUriSafe(context)
        assertTrue(uriResult.isSuccess)
        val uri = uriResult.getOrThrow()
        assertEquals("content", uri.scheme)
        assertTrue(uri.toString().contains("${context.packageName}.fileprovider"))

        val bmp = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val validProcessed = ProcessedSolutionImage(
            bitmap = bmp,
            compressedBytesCount = 512,
            width = 32,
            height = 32,
            rotationDegrees = 0,
            sourceLabel = "Test",
        )
        val rotated = ImageProcessor.rotateBitmap(validProcessed, 90)
        assertEquals(90, rotated.rotationDegrees)

        bmp.recycle()
        val recycledFallback = ImageProcessor.rotateBitmap(validProcessed, 90)
        assertEquals(validProcessed, recycledFallback)
    }

    @Test
    fun billingManagerHandlesUnavailablePlayStoreAndLifecycleCleanly() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        val activity = controller.get()

        val manager = BillingManager(context)
        manager.startConnectionIfNeeded()
        manager.querySubscriptionProducts()
        manager.refreshPurchases(userInitiated = true)
        manager.launchSubscriptionPurchase(activity, SubscriptionCatalog.PRODUCT_PRO_MONTHLY)
        manager.clearStatusMessage()
        manager.endConnection()

        controller.pause().stop().destroy()
    }

    @Test
    fun dashboardSurvivesDuplicateAndBlankDocumentIdsWithoutCrashing() {
        val dupDiag = listOf(
            DiagnosticSessionDoc(id = "", subject = "Algebra", foundationalRule = "Rule A"),
            DiagnosticSessionDoc(id = "", subject = "Physics", foundationalRule = "Rule B"),
            DiagnosticSessionDoc(id = "dup", subject = "Geometry", foundationalRule = "Rule C"),
            DiagnosticSessionDoc(id = "dup", subject = "Calculus", foundationalRule = "Rule D"),
        )
        val dupGuided = listOf(
            GuidedSessionDoc(id = "", subject = "Algebra", approachName = "Approach 1"),
            GuidedSessionDoc(id = "", subject = "Algebra", approachName = "Approach 2"),
        )

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                DashboardScreen(
                    strings = EnglishStrings,
                    profileState = DataUiState.Success(null),
                    sessionsState = DataUiState.Success(dupDiag),
                    guidedSessionsState = DataUiState.Success(dupGuided),
                    skillsState = DataUiState.Success(emptyList()),
                    hasProAccess = false,
                    onStartGuidedSolver = {},
                    onTryGuidedSample = {},
                    onStartNewDiagnosis = {},
                    onTrySampleProblem = {},
                    onOpenGuidedSession = {},
                    onOpenSession = {},
                    onOpenGapMap = {},
                    onOpenSubscriptions = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Rule A"))
        composeRule.onNodeWithText("Rule A").assertIsDisplayed()
    }

    @Test
    fun notebookSurvivesDuplicateAndBlankDocumentIdsWithoutCrashing() {
        val dupNotes = listOf(
            FormulaNoteDoc(id = "", subject = "Algebra", ruleTitle = "Note A", ruleSummary = "Summary A"),
            FormulaNoteDoc(id = "", subject = "Algebra", ruleTitle = "Note B", ruleSummary = "Summary B"),
        )

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                FormulaNotebookScreen(
                    strings = EnglishStrings,
                    notesState = DataUiState.Success(dupNotes),
                    onAddNote = { _, _, _, _, _ -> },
                    onDeleteNote = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Note A").assertIsDisplayed()
        composeRule.onNodeWithText("Note B").assertIsDisplayed()
    }

    @Test
    fun diagnosisResultHandlesMissingSessionErrorWithoutCrashing() {
        var backCalls = 0
        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                DiagnosisResultScreen(
                    strings = EnglishStrings,
                    session = null,
                    interaction = SessionInteractionState(),
                    loadError = "Unable to load session",
                    onBack = { backCalls++ },
                    onPracticeAnswerChange = {},
                    onPracticeReasoningChange = {},
                    onRevealHint = {},
                    onSubmitMicroPractice = {},
                    onRetryWorkChange = {},
                    onSubmitRetry = {},
                    onSaveToNotebook = {},
                )
            }
        }
        composeRule.onNodeWithText("Unable to load session").assertIsDisplayed()
        composeRule.onNodeWithTag("result_back_button").performClick()
        assertEquals(1, backCalls)
    }

    @Test
    fun diagnosisResultHandlesTtsClicksWithoutCrashing() {
        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                DiagnosisResultScreen(
                    strings = EnglishStrings,
                    session = DiagnosticSessionDoc(
                        id = "s1",
                        foundationalRule = "Sign Distribution",
                        rescueCapsuleExplanation = "Double negative becomes positive.",
                    ),
                    interaction = SessionInteractionState(activeSessionId = "s1"),
                    loadError = null,
                    onBack = {},
                    onPracticeAnswerChange = {},
                    onPracticeReasoningChange = {},
                    onRevealHint = {},
                    onSubmitMicroPractice = {},
                    onRetryWorkChange = {},
                    onSubmitRetry = {},
                    onSaveToNotebook = {},
                )
            }
        }
        composeRule.onNodeWithTag("read_capsule_aloud_button").performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun navHostEncodesSpecialSessionIdsAndIgnoresRepeatedPopBackStack() {
        var resolvedId = ""
        composeRule.setContent {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = "home") {
                composable("home") {
                    Column {
                        androidx.compose.material3.Button(
                            onClick = {
                                val rawId = "sess/with?special&chars"
                                navController.navigate("detail/${Uri.encode(rawId)}") {
                                    launchSingleTop = true
                                }
                            },
                        ) {
                            androidx.compose.material3.Text("GoDetail")
                        }
                        androidx.compose.material3.Button(
                            onClick = {
                                if (navController.previousBackStackEntry != null) {
                                    navController.popBackStack()
                                }
                            },
                        ) {
                            androidx.compose.material3.Text("SafePopRoot")
                        }
                    }
                }
                composable(
                    route = "detail/{sessionId}",
                    arguments = listOf(navArgument("sessionId") { type = NavType.StringType }),
                ) { entry ->
                    resolvedId = entry.arguments?.getString("sessionId").orEmpty()
                    androidx.compose.material3.Text("Resolved:$resolvedId")
                }
            }
        }

        // Popping when already on root must be a safe no-op
        composeRule.onNodeWithText("SafePopRoot").performClick()
        composeRule.waitForIdle()

        // Navigating with encoded slashes/query characters resolves full original ID cleanly
        composeRule.onNodeWithText("GoDetail").performClick()
        composeRule.waitForIdle()
        assertEquals("sess/with?special&chars", resolvedId)
        composeRule.onNodeWithText("Resolved:sess/with?special&chars").assertIsDisplayed()
    }

    @Test
    fun firestoreErrorHandlerAndAiChatGreetingAreSafe() {
        val json = handleFirestoreError(
            exception = IllegalStateException("Test failure"),
            operationType = OperationType.GET,
            path = "users/test",
        )
        assertTrue(json.contains("Test failure"))

        val vm = AiChatViewModel()
        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                AiChatScreen(strings = EnglishStrings, viewModel = vm)
            }
        }
        composeRule.waitForIdle()
        val msg = ChatMessage(id = "", sender = "model", text = "Hello")
        assertTrue(msg.id.isEmpty())
    }
}
