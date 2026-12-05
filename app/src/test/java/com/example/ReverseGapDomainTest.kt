package com.example

import com.example.billing.BillingUiState
import com.example.billing.SubscriptionCatalog
import com.example.data.GuidedSessionDoc
import com.example.domain.KnowledgeTaxonomy
import com.example.domain.MasteryState
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.example.ui.GuidedSessionInteractionState
import com.example.ui.SolverStepPhase
import com.example.ui.computeSolverStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReverseGapDomainTest {

    @Test
    fun `taxonomy prerequisite and unlock links reference valid skill IDs`() {
        val allIds = KnowledgeTaxonomy.skillGraph.map { it.id }.toSet()
        KnowledgeTaxonomy.skillGraph.forEach { node ->
            assertTrue("Missing English title for ${node.id}", node.titleEn.isNotBlank())
            assertTrue("Missing Arabic title for ${node.id}", node.titleAr.isNotBlank())
            node.prerequisites.forEach { prereq ->
                assertTrue("Invalid prerequisite $prereq on ${node.id}", prereq in allIds)
            }
            node.unlocks.forEach { unlock ->
                assertTrue("Invalid unlock $unlock on ${node.id}", unlock in allIds)
            }
        }
    }

    @Test
    fun `subjects cover all requested global domains including Auto-detect`() {
        val subjectIds = KnowledgeTaxonomy.subjects.map { it.id }.toSet()
        val expected = setOf(
            "Auto-detect", "Mathematics", "Algebra", "Geometry", "Physics",
            "Chemistry", "Biology", "English", "Arabic", "Programming",
            "Logical Reasoning", "Other",
        )
        assertTrue(subjectIds.containsAll(expected))
        KnowledgeTaxonomy.subjects.forEach { opt ->
            assertFalse(opt.label(AppLanguage.ENGLISH).isBlank())
            assertFalse(opt.label(AppLanguage.ARABIC).isBlank())
        }
    }

    @Test
    fun `bilingual strings provide distinct non-empty English and Arabic copy`() {
        val en = stringsFor(AppLanguage.ENGLISH)
        val ar = stringsFor(AppLanguage.ARABIC)

        assertEquals("Alex Tutor", en.appName)
        assertEquals("أليكس تيوتور", ar.appName)
        assertFalse(en.heroHeadline.isBlank())
        assertFalse(ar.heroHeadline.isBlank())
        assertFalse(en.diagnosePrimaryButton == ar.diagnosePrimaryButton)
        assertFalse(en.modeAButton == ar.modeAButton)
        assertEquals("Guide Me Through This Question", en.modeAButton)
        assertEquals("ساعدني في حل هذا السؤال خطوة بخطوة", ar.modeAButton)
        assertFalse(en.guidedTabText.isBlank())
        assertFalse(ar.guidedTabText.isBlank())
        assertFalse(en.guidedTabCamera.isBlank())
        assertFalse(ar.guidedTabCamera.isBlank())
        assertFalse(en.guidedNextStepButton == ar.guidedNextStepButton)
        assertFalse(en.guidedPrevStepButton == ar.guidedPrevStepButton)
        assertNotNull(en.section2TurningPoint)
        assertNotNull(ar.section2TurningPoint)
    }

    @Test
    fun `mastery state falls back safely on unknown wire values`() {
        assertEquals(MasteryState.MASTERED, MasteryState.fromWire("mastered"))
        assertEquals(MasteryState.NEEDS_PRACTICE, MasteryState.fromWire("needs_practice"))
        assertEquals(MasteryState.NOT_ASSESSED, MasteryState.fromWire("unexpected_future_value"))
        assertEquals(MasteryState.NOT_ASSESSED, MasteryState.fromWire(null))
    }

    @Test
    fun `subscription catalog and billing state expose expected SKUs and entitlement logic`() {
        assertEquals(3, SubscriptionCatalog.allSubscriptionIds.size)
        assertTrue(SubscriptionCatalog.PRODUCT_PRO_MONTHLY in SubscriptionCatalog.allSubscriptionIds)
        assertTrue(SubscriptionCatalog.PRODUCT_PRO_ANNUAL in SubscriptionCatalog.allSubscriptionIds)
        assertTrue(SubscriptionCatalog.PRODUCT_EDUCATOR_MONTHLY in SubscriptionCatalog.allSubscriptionIds)

        assertFalse(BillingUiState().hasActivePro)
        assertTrue(BillingUiState(activeProductIds = setOf(SubscriptionCatalog.PRODUCT_PRO_ANNUAL)).hasActivePro)

        val guidedDefault = GuidedSessionDoc()
        assertEquals("active", guidedDefault.guidedStatus)
        assertFalse(guidedDefault.finalUnderstandingPassed)
        assertEquals("intermediate", guidedDefault.difficultyLevel)

        val diagDefault = com.example.data.DiagnosticSessionDoc()
        assertEquals("Auto-detect", diagDefault.subject)
        assertEquals("intermediate", diagDefault.difficultyLevel)
        assertEquals("", diagDefault.topic)

        val en = stringsFor(AppLanguage.ENGLISH)
        val ar = stringsFor(AppLanguage.ARABIC)
        assertEquals("Foundational", en.difficultyFoundational)
        assertEquals("أساسي", ar.difficultyFoundational)
        assertEquals("Intermediate", en.difficultyIntermediate)
        assertEquals("Advanced", en.difficultyAdvanced)
    }

    @Test
    fun `solverStep pauses AI and requires user action at decision and verify phases`() {
        val session = GuidedSessionDoc(
            id = "gs_1",
            understandExplanation = "Isolate x step by step.",
            approachWhy = "Inverse operations preserve equality.",
            nextStudentPrompt = "Subtract 5 from both sides",
            suggestedChoices = listOf("3(2x - 4) = 18", "3(2x - 4) = 28"),
            understandingEvaluationPrompt = "Why did we subtract 5 first?",
        )

        val step1 = computeSolverStep(session, SolverStepPhase.UNDERSTAND, GuidedSessionInteractionState())
        assertEquals(1, step1.stepNumber)
        assertFalse(step1.userActionRequired)
        assertFalse(step1.isAiPaused)

        val step3Paused = computeSolverStep(session, SolverStepPhase.SOLVE, GuidedSessionInteractionState())
        assertTrue(step3Paused.userActionRequired)
        assertTrue(step3Paused.isAiPaused)
        assertEquals("Subtract 5 from both sides", step3Paused.promptForStudent)
        assertEquals(2, step3Paused.suggestedChoices.size)

        val step3Processing = computeSolverStep(
            session,
            SolverStepPhase.SOLVE,
            GuidedSessionInteractionState(submittingStep = true),
        )
        assertFalse(step3Processing.userActionRequired)
        assertFalse(step3Processing.isAiPaused)
        assertTrue(step3Processing.isProcessing)

        val completedSession = session.copy(
            guidedStatus = "completed",
            finalUnderstandingPassed = true,
            completedStepsLog = listOf("3(2x - 4) = 18"),
        )
        val step4Done = computeSolverStep(completedSession, SolverStepPhase.VERIFY, GuidedSessionInteractionState())
        assertTrue(step4Done.isCompleted)
        assertFalse(step4Done.userActionRequired)
    }
}

