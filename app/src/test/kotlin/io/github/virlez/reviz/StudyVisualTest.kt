package io.github.virlez.reviz

import android.content.Intent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StudyVisualTest {
    @Test fun confusionFormulasUseTheExpectedCellsAndResults() {
        assertEquals(.84, MatrixMetric.Accuracy.ratio, .00001)
        assertEquals(.6, MatrixMetric.Precision.ratio, .00001)
        assertEquals(18.0 / 22, MatrixMetric.Recall.ratio, .00001)
        assertEquals(36.0 / 52, MatrixMetric.F1.ratio, .00001)
        assertEquals(setOf(ConfusionCell.FP), MatrixMetric.Precision.otherTerms)
        assertEquals(setOf(ConfusionCell.FN), MatrixMetric.Recall.otherTerms)
        assertTrue(MatrixMetric.Recall.example.contains("18 ÷ (18 + 4) ≈ 81,8"))
    }

    @Test fun chapterLinksOpenTheFrenchPdfAtTheRightPage() {
        val ai = requireNotNull(syllabusIntent(chapterSyllabusUrl(
            Certification.Ai, "https://istqb.org/certifications/certified-tester-ai-testing-ct-ai/", "14–21"
        ))?.data)
        assertEquals("cftl.fr", ai.host)
        assertTrue(ai.path.orEmpty().endsWith("ISTQB-_CT-AI_Syllabus_v2.0-FR.pdf"))
        assertEquals("page=14", ai.fragment)
        val genAi = requireNotNull(syllabusIntent(chapterSyllabusUrl(
            Certification.GenAi, "https://cftl.fr/wp-content/uploads/2026/06/CT-GenAI-Syllabus-v1.1-FR.pdf", "20–34"
        ))?.data)
        assertEquals("cftl.fr", genAi.host)
        assertTrue(genAi.path.orEmpty().endsWith("CT-GenAI-Syllabus-v1.1-FR.pdf"))
        assertEquals("page=20", genAi.fragment)
    }

    @Test fun officialLinkUsesAndroidIntentOnlyForHttps() {
        val intent = syllabusIntent("https://istqb.org/certifications/")!!
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("istqb.org", intent.data!!.host)
        assertNull(syllabusIntent("http://istqb.org"))
        assertNull(syllabusIntent("file:///sdcard/syllabus.pdf"))
    }
}
