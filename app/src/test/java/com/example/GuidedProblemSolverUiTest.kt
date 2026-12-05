package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.LayoutDirection
import com.example.i18n.ArabicStrings
import com.example.i18n.EnglishStrings
import com.example.ui.GuidedDraftState
import com.example.ui.SolverStepPhase
import com.example.ui.components.GuidedProblemSolver
import com.example.ui.components.GuidedSolverInputTab
import com.example.ui.theme.ReverseGapTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GuidedProblemSolverUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tabbedInterfaceSwitchesBetweenTextAndCameraInput() {
        var selectedTab by mutableStateOf(GuidedSolverInputTab.TEXT)
        var activePhase by mutableStateOf(SolverStepPhase.UNDERSTAND)

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                GuidedProblemSolver(
                    strings = EnglishStrings,
                    draft = GuidedDraftState(selectedSubject = "Auto-detect"),
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    activePhase = activePhase,
                    onSelectPhase = { activePhase = it },
                )
            }
        }

        composeRule.onNodeWithTag("guided_question_input").assertIsDisplayed()
        composeRule.onNodeWithTag("guided_camera_button").assertDoesNotExist()

        composeRule.onNodeWithTag("guided_input_tab_camera").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("guided_camera_button").assertIsDisplayed()
        composeRule.onNodeWithTag("guided_pick_photos_button").assertIsDisplayed()
        composeRule.onNodeWithTag("guided_pick_pdf_button").assertIsDisplayed()

        composeRule.onNodeWithTag("guided_input_tab_text").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("guided_question_input").assertIsDisplayed()
    }

    @Test
    fun navigationRailHighlightsActivePhaseAndSurfacesPauseCue() {
        var selectedTab by mutableStateOf(GuidedSolverInputTab.TEXT)
        var activePhase by mutableStateOf(SolverStepPhase.UNDERSTAND)

        composeRule.setContent {
            ReverseGapTheme(isArabic = false) {
                GuidedProblemSolver(
                    strings = EnglishStrings,
                    draft = GuidedDraftState(selectedSubject = "Auto-detect"),
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    activePhase = activePhase,
                    onSelectPhase = { activePhase = it },
                    completedPhases = setOf(SolverStepPhase.UNDERSTAND),
                    userActionRequired = true,
                )
            }
        }

        composeRule.onNodeWithTag("solver_navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("solver_rail_phase_0").assertIsSelected()
        composeRule.onNodeWithTag("solver_rail_phase_2").assertIsNotSelected()

        composeRule.onNodeWithTag("solver_rail_phase_2").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("solver_rail_phase_2").assertIsSelected()
        composeRule.onNodeWithTag("solver_rail_phase_0").assertIsNotSelected()
        composeRule.onNodeWithTag("guided_phase_preview_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(EnglishStrings.guidedStep3Title).assertIsDisplayed()
        composeRule.onNodeWithText(EnglishStrings.guidedAiPausedBadge).assertIsDisplayed()
    }

    @Test
    fun arabicRtlLayoutRendersGuidedProblemSolverCleanly() {
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                ReverseGapTheme(isArabic = true) {
                    GuidedProblemSolver(
                        strings = ArabicStrings,
                        draft = GuidedDraftState(selectedSubject = "Auto-detect"),
                        selectedTab = GuidedSolverInputTab.TEXT,
                        onSelectTab = {},
                        activePhase = SolverStepPhase.APPROACH,
                        onSelectPhase = {},
                    )
                }
            }
        }

        composeRule.onNodeWithTag("solver_navigation_rail").assertIsDisplayed()
        composeRule.onNodeWithTag("solver_rail_phase_1").assertIsSelected()
        composeRule.onNodeWithTag("guided_phase_preview_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(ArabicStrings.guidedStep2Title).assertIsDisplayed()
    }
}
