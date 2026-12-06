package com.example

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AuthFlowContainer
import com.example.auth.AuthRepository
import com.example.auth.AuthVerifyEmailScreen
import com.example.auth.AuthViewModel
import com.example.auth.GoogleSignInLauncher
import com.example.auth.findActivity
import com.example.i18n.ArabicStrings
import com.example.i18n.EnglishStrings
import com.example.ui.theme.ReverseGapTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
class GoogleSignInAndAuthTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var authRepository: AuthRepository
    private lateinit var authViewModel: AuthViewModel

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        authRepository = AuthRepository(db = db, auth = FirebaseAuth.getInstance())
        authViewModel = AuthViewModel(authRepository)
    }

    @Test
    fun googleServicesWebClientIdMatchesExpectedProjectClientId() {
        val webClientId = context.getString(R.string.default_web_client_id)
        assertEquals(
            "841338349207-acv3jo5a98qspt7li3a56uvdnbdk80j6.apps.googleusercontent.com",
            webClientId,
        )
        assertEquals("com.aistudio.reversegap.tkmqzv", context.packageName)
        assertEquals(
            "ai-studio-android-reverseg-785a83e4-9aa2-47ad-8a6a-7da2b1e42088",
            context.getString(R.string.firestore_database_id),
        )
    }

    @Test
    fun findActivityUnwrapsNestedContextWrappers() {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
        val activity = controller.get()
        val wrapped = ContextWrapper(ContextWrapper(activity))
        assertEquals(activity, wrapped.findActivity())
        assertNull(context.findActivity())
    }

    @Test
    fun blankGoogleIdTokenTriggersErrorInViewModel() {
        authViewModel.signInWithGoogleIdToken("   ")
        assertFalse(authViewModel.isLoading.value)
        assertEquals("Google ID token was empty.", authViewModel.errorMessage.value)
    }

    @Test
    fun welcomeGoogleSignInButtonHandlesErrorAndCancellationReactively() {
        var triggerError = true
        var receivedTokens = mutableListOf<String>()
        var cancelCount = 0

        val launcher: GoogleSignInLauncher = { _, _, _, onCancelled, onError ->
            if (triggerError) {
                onError("No Google account is available on this device.")
            } else {
                cancelCount++
                onCancelled()
            }
        }

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                AuthFlowContainer(
                    authViewModel = authViewModel,
                    strings = EnglishStrings,
                    onToggleLanguage = {},
                    onAuthSuccess = {},
                    googleSignInLauncher = launcher,
                )
            }
        }

        composeRule.onNodeWithTag("google_sign_in_button").performClick()
        composeRule.waitForIdle()

        // ErrorBanner must appear reactively now that collectAsStateWithLifecycle is used
        composeRule.onNodeWithText("No Google account is available on this device.")
            .performScrollTo()
            .assertIsDisplayed()

        // Clicking again with cancellation clears loading cleanly and clears error
        triggerError = false
        composeRule.onNodeWithTag("google_sign_in_button").performClick()
        composeRule.waitForIdle()

        assertEquals(1, cancelCount)
        assertFalse(authViewModel.isLoading.value)
        assertNull(authViewModel.errorMessage.value)
        assertTrue(receivedTokens.isEmpty())
    }

    @Test
    fun welcomeScreenLanguageToggleAndNavigationClicksWorkAcrossAllAuthSubScreens() {
        var useArabic by mutableStateOf(false)
        var loginGoogleClicked = false

        val launcher: GoogleSignInLauncher = { _, _, _, _, onError ->
            loginGoogleClicked = true
            onError("Credential Manager invoked from Login")
        }

        composeRule.setContent {
            val strings = if (useArabic) ArabicStrings else EnglishStrings
            ReverseGapTheme(isArabic = useArabic) {
                AuthFlowContainer(
                    authViewModel = authViewModel,
                    strings = strings,
                    onToggleLanguage = { useArabic = !useArabic },
                    onAuthSuccess = {},
                    googleSignInLauncher = launcher,
                )
            }
        }

        // Toggle language EN -> AR -> EN
        composeRule.onNodeWithTag("welcome_language_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(useArabic)

        composeRule.onNodeWithTag("welcome_language_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertFalse(useArabic)

        // Navigate Welcome -> Login
        composeRule.onNodeWithTag("navigate_to_login_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("login_submit_button").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("login_email_input").performScrollTo().performTextInput("student@example.com")
        composeRule.onNodeWithTag("login_password_input").performScrollTo().performTextInput("secret123")
        composeRule.onNodeWithTag("login_password_visibility_toggle").performClick()
        composeRule.onNodeWithTag("login_submit_button").performScrollTo().assertIsEnabled()

        // Click Continue with Google inside Login screen
        composeRule.onNodeWithTag("login_google_sign_in_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(loginGoogleClicked)
        composeRule.onNodeWithText("Credential Manager invoked from Login")
            .performScrollTo()
            .assertIsDisplayed()

        // Navigate Login -> Forgot Password -> Back -> Register
        composeRule.onNodeWithTag("forgot_password_link").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forgot_submit_button").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("forgot_email_input").performScrollTo().performTextInput("student@example.com")
        composeRule.onNodeWithTag("forgot_submit_button").performScrollTo().assertIsEnabled()

        composeRule.onNodeWithTag("back_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("navigate_to_register_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Register password mismatch blocks submission and shows ErrorBanner
        composeRule.onNodeWithTag("register_name_input").performTextInput("Alex Student")
        composeRule.onNodeWithTag("register_email_input").performTextInput("student@example.com")
        composeRule.onNodeWithTag("register_password_input").performTextInput("password1")
        composeRule.onNodeWithTag("register_confirm_password_input").performTextInput("password2")
        composeRule.onNodeWithTag("register_password_visibility_toggle").performClick()
        composeRule.onNodeWithTag("register_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Passwords do not match.")
            .performScrollTo()
            .assertIsDisplayed()

        // Navigate Register -> Back to Welcome
        composeRule.onNodeWithTag("back_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun verifyEmailScreenButtonsRenderAndRespondToClicks() {
        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                AuthVerifyEmailScreen(
                    strings = EnglishStrings,
                    authViewModel = authViewModel,
                )
            }
        }

        composeRule.onNodeWithTag("check_verification_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("resend_verification_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("auth_sign_out_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
    }
}
