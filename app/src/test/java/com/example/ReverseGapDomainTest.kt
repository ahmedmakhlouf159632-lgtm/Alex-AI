package com.example

import com.example.domain.KnowledgeTaxonomy
import com.example.domain.MasteryState
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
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
    fun `bilingual strings provide distinct non-empty English and Arabic copy`() {
        val en = stringsFor(AppLanguage.ENGLISH)
        val ar = stringsFor(AppLanguage.ARABIC)

        assertEquals("Reverse-Gap Tutor", en.appName)
        assertEquals("المعلم التشخيصي", ar.appName)
        assertFalse(en.heroHeadline.isBlank())
        assertFalse(ar.heroHeadline.isBlank())
        assertFalse(en.diagnosePrimaryButton == ar.diagnosePrimaryButton)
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
}
