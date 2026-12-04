package io.github.virlez.reviz

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class StudyGuideTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Test fun importsCompleteGuidesAndIndexesDiagramNotesAndRecallForBothCertifications() {
        for (certification in Certification.entries) {
            context.deleteDatabase(certification.databaseName)
            val original = context.assets.open(certification.guideFile).bufferedReader().use { JSONObject(it.readText()) }
            val decoded = parseStudyGuides(original)
            val store = QuizStore(context, certification)
            val shelf = store.shelf()
            val expectedCount = if (certification == Certification.Ai) 7 else 5
            assertEquals(expectedCount, decoded.size)
            assertEquals((1..expectedCount).toList(), shelf.bank.chapters.map { it.id })

            for (chapter in shelf.bank.chapters) {
                val guide = decoded.getValue(chapter.id)
                assertEquals(guide, chapter.guide)
                assertTrue(guide.sections.size >= 2)
                assertTrue(guide.sections.any { it.diagram != null })
                assertTrue(guide.recall.isNotEmpty())
                val diagramNode = guide.sections.firstNotNullOf { it.diagram }.nodes.first().label
                assertTrue(shelf.findChapters(diagramNode).any { it.id == chapter.id })
                assertTrue(shelf.findChapters(guide.recall.first().question).any { it.id == chapter.id })
            }
            assertTrue(shelf.findChapters("ZZZ-NON-EXISTANT").isEmpty())
            assertTrue(store.load().first.chapters.all { it.guide == null })
            if (certification == Certification.Ai) {
                assertEquals(listOf(1), shelf.findChapters("Frontier AI").map { it.id })
                val frontier = decoded.getValue(1).recall.single { it.question.contains("Frontier AI") }
                assertEquals("AI-1.1.2", frontier.ref)
                assertTrue(frontier.answer.contains("IA étroite"))
                assertTrue("Conserver les schémas natifs historiques", shelf.bank.chapters.any { chapter ->
                    chapter.cards.any { it.visual.isNotBlank() }
                })
            }
        }
    }

    @Test fun upgradesExistingDatabasesWithoutTouchingReadChaptersQuizOrHistory() {
        for (certification in Certification.entries) {
            context.deleteDatabase(certification.databaseName)
            val store = QuizStore(context, certification)
            val bank = store.shelf().bank
            val question = bank.questions.first()
            val checked = QuizSession.create(listOf(question), Random(0))
                .copy(responses = mapOf(question.id to question.correct)).check(question)
            val finished = checked.advance()
            assertTrue(store.setRead(1, true))
            assertTrue(store.save(bank, finished, question.id))
            StudyDatabase(context, certification).use { database ->
                assertEquals(1, database.writableDatabase.delete("settings", "key = ?", arrayOf("studyGuide")))
                database.writableDatabase.version = certification.databaseVersion - 1
            }

            val updated = QuizStore(context, certification).shelf()
            assertTrue(updated.bank.chapters.all { it.guide != null })
            assertEquals(bank.questions.map { it.id }, updated.bank.questions.map { it.id })
            assertEquals(setOf(1), updated.read)
            assertEquals(finished, updated.practice)
            assertEquals(mapOf(question.id to true), updated.answers)
            assertEquals(1, updated.history.size)
        }
    }
}
