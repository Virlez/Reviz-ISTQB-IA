package io.github.virlez.reviz

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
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
class StudyLibraryTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val store get() = QuizStore(context)

    @Before fun clear() { context.deleteDatabase("reviz.db") }

    @Test fun bundledBankMatchesSyllabusAndOffersEachPracticeWeight() {
        val bank = store.shelf().bank
        val expected = """
            1.1.1 1.1.2 1.1.3 1.1.4 1.1.5 1.1.6 1.1.7 1.1.8
            2.1.1 2.1.2 2.2.1
            3.1.1 3.1.2 3.1.4 3.2.1 3.2.3 3.3.1 3.4.1 3.4.3
            4.1.1 4.1.2 4.1.3 4.2.1 4.2.2 4.3.1 4.3.2
            5.1.1 5.1.2 5.1.3 5.1.4 5.1.5 5.1.6
            6.1.1 6.1.2 6.1.3 6.1.4 6.1.5 6.1.7 6.1.8 6.1.9 6.1.10
            7.1.1 7.1.2
        """.trim().split(Regex("\\s+")).toSet()
        val application = setOf("3.3.1", "4.2.2", "5.1.5", "6.1.5")
        assertEquals(7, bank.chapters.size)
        assertEquals(270, bank.byId.size)
        assertEquals(270, bank.questions.map { it.prompt }.toSet().size)
        assertEquals(expected, bank.questions.map { it.objective }.toSet())
        for (question in bank.questions) {
            assertTrue(bank.chapters.any { it.id == question.chapter })
            assertEquals(question.chapter.toString(), question.objective.substringBefore('.'))
            assertTrue(question.explanation.isNotBlank())
            assertEquals(if (question.objective in application) "K3" else "K2", question.level)
            assertTrue(question.correct.size in 1..3)
            assertEquals(question.correct.size + 3, question.choices.distinct().size)
            assertTrue(question.correct.all { it in question.choices.indices })
            if (!question.practiceOnly) assertEquals(if (question.level == "K3") 2 else 1, question.points)
            else assertEquals(question.correct.size, question.points)
        }
        assertEquals(46, bank.filter(series = "istqb-a").size)
        assertEquals(40, bank.filter(series = "astqb-v2").size)
        assertEquals(2, bank.filter(series = "gasq-en").size)
        assertTrue(bank.questions.filter { it.objective == "3.3.1" }.all { it.calculator })
        assertTrue(bank.chapters.all { it.cards.size == 2 })
        bank.chapters.forEach { chapter ->
            assertEquals(setOf(1, 2, 3), QuizSession.draw(bank.filter(chapter.id), 5, Random(chapter.id))
                .entries.map { bank.byId.getValue(it.id).points }.toSet())
        }
    }

    @Test fun officialDrawKeepsQuestionCountWeightsAndChapterDistribution() {
        val bank = store.shelf().bank
        val rules = requireNotNull(bank.exam)
        assertEquals(listOf(60, 75, 29), listOf(rules.minutes, rules.extendedMinutes, rules.passing))
        repeat(20) { seed ->
            val session = rules.draw(bank, rules.extendedMinutes, 500, Random(seed))
            val selected = session.entries.map { bank.byId.getValue(it.id) }
            assertEquals(40, selected.size)
            assertEquals(40, selected.map { it.id }.toSet().size)
            assertTrue(selected.none { it.practiceOnly })
            assertEquals(44, session.score(bank).total)
            assertEquals(4500500L, session.deadline!!.toLong())
            assertEquals(4500L, session.secondsRemaining(500))
            for ((index, weights) in rules.distribution.withIndex()) {
                for ((level, count) in listOf("K2", "K3").zip(weights)) {
                    assertEquals(count, selected.count { it.chapter == index + 1 && it.level == level })
                }
            }
        }
    }

    @Test fun resumesAndExpiresALegacyExamOnceAtTheExactDeadline() {
        val bank = store.shelf().bank
        val question = bank.byId.getValue(19)
        val session = QuizSession.create(listOf(question)).copy(deadline = 1_000)
        val answer = question.correct.first()
        val legacy = JSONObject("""
            {"read":[1],"entrainement":null,"examen":{"entries":[{"id":19,"order":[0,1,2,3]}],"position":0,
            "responses":{"19":[$answer]},"checked":{},"deadline":1000,"finished":false}}
        """.trimIndent())
        StudyDatabase(context).use { assertTrue(it.save(legacy.toString())) }
        assertFalse(store.shelf(now = 999).exam!!.finished)
        val expired = store.shelf(now = 1_000)
        assertTrue(expired.exam!!.expired)
        assertTrue(expired.exam!!.finished)
        assertEquals(QuizMode.Exam, expired.history.single().mode)
        assertEquals(setOf(1), expired.read)
        assertTrue(store.save(bank, session, mode = QuizMode.Exam, now = 1_001))
        assertEquals(1, store.shelf(now = 1_002).history.size)
        assertTrue(store.shelf(now = 1_002).exam!!.expired)
        assertEquals(setOf(answer), store.shelf(now = 1_002).exam!!.responses[19])
    }

    @Test fun searchesExpressCardsAndPersistsReadChapters() {
        val shelf = store.shelf()
        assertEquals(listOf(7), shelf.findChapters("quantification conversion").map { it.id })
        assertTrue(3 in shelf.findChapters("metriques confusion").map { it.id })
        assertTrue(shelf.findChapters("texte introuvable 53934").isEmpty())
        assertTrue(store.setRead(3, true))
        assertEquals(setOf(3), store.shelf().read)
        assertTrue(store.setRead(3, false))
        assertTrue(store.shelf().read.isEmpty())
    }

    @Test fun staleExamExpiryCannotReplaceANewAttempt() {
        val bank = store.shelf().bank
        val original = QuizSession.create(listOf(bank.questions.first())).copy(deadline = 1_000)
        val replacement = QuizSession.create(listOf(bank.questions.last())).copy(deadline = 3_000)
        assertTrue(store.save(bank, original, mode = QuizMode.Exam, now = 0))
        assertTrue(store.save(bank, replacement, mode = QuizMode.Exam, now = 999))
        assertTrue(store.save(bank, original.submit(expired = true), mode = QuizMode.Exam, now = 1_000))
        val shelf = store.shelf(now = 1_000)
        assertEquals(replacement, shelf.exam)
        assertTrue(shelf.history.isEmpty())
    }
}
