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

    @Test fun officialLinkUsesAndroidIntentOnlyForHttps() {
        val intent = syllabusIntent("https://istqb.org/certifications/")!!
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("istqb.org", intent.data!!.host)
        assertNull(syllabusIntent("http://istqb.org"))
        assertNull(syllabusIntent("file:///sdcard/syllabus.pdf"))
    }
}
