package io.github.virlez.reviz

import android.content.Intent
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
class GenAiCertificationTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Before fun resetDatabases() {
        Certification.entries.forEach { context.deleteDatabase(it.databaseName) }
    }

    @Test fun importsFiveChaptersAndBuildsTheOfficialExamDistribution() {
        val shelf = QuizStore(context, Certification.GenAi).shelf()
        val bank = shelf.bank
        assertEquals((1..5).toList(), bank.chapters.map { it.id })
        assertEquals(80, bank.questions.size)
        assertEquals(37, bank.questions.map { it.objective }.distinct().size)
        assertEquals(bank.questions.size, bank.byId.size)
        assertEquals(setOf("K1", "K2", "K3"), bank.questions.map { it.level }.toSet())
        bank.questions.forEach { question ->
            assertTrue(question.objective.startsWith("GenAI-${question.chapter}."))
            assertTrue(question.correct.isNotEmpty())
            assertTrue(question.correct.all { it in question.choices.indices })
            assertEquals(if (question.level == "K3") 2 else 1, question.points)
        }
        val rules = requireNotNull(bank.exam)
        assertEquals(60, rules.minutes)
        assertEquals(75, rules.extendedMinutes)
        assertEquals(30, rules.passing)
        assertEquals(46, rules.total)
        assertEquals(rules.objectives.mapValues { (_, count) -> 2 * count },
            bank.questions.groupingBy { it.objective }.eachCount())
        val selections = mutableSetOf<Set<Int>>()
        repeat(30) { seed ->
            val exam = rules.draw(bank, 75, 1_000L, Random(seed))
            val questions = exam.entries.map { bank.byId.getValue(it.id) }
            val selectedIds = questions.map { it.id }.toSet()
            assertEquals(40, selectedIds.size)
            selections += selectedIds
            assertEquals(mapOf(1 to 7, 2 to 11, 3 to 10, 4 to 5, 5 to 7), questions.groupingBy { it.chapter }.eachCount())
            assertEquals(mapOf("K1" to 8, "K2" to 26, "K3" to 6), questions.groupingBy { it.level }.eachCount())
            assertEquals(setOf("GenAI-1.1.2", "GenAI-2.1.1", "GenAI-3.2.2"),
                questions.groupingBy { it.objective }.eachCount().filterValues { it == 2 }.keys)
            assertEquals(46, exam.score(bank).total)
            assertEquals(4_501_000L, requireNotNull(exam.deadline))
        }
        assertTrue("La sélection doit varier entre deux examens", selections.size > 1)
        assertEquals(bank.byId.keys, selections.flatten().toSet())
        val syllabus = requireNotNull(syllabusIntent(shelf.officialUrl))
        assertEquals(Intent.ACTION_VIEW, syllabus.action)
        assertEquals("cftl.fr", syllabus.data?.host)
    }

    @Test fun upgradesTheFirstGenAiBankWithoutResettingAnExistingSession() {
        val store = QuizStore(context, Certification.GenAi)
        val oldQuestionId = 1_011_101
        val before = store.shelf().bank
        val question = before.byId.getValue(oldQuestionId)
        val session = QuizSession.create(listOf(question), Random(0)).toggle(question, question.correct.first())
        assertTrue(store.setRead(question.chapter, true))
        assertTrue(store.save(before, session))

        StudyDatabase(context, Certification.GenAi).use { database ->
            assertEquals(40, database.writableDatabase.delete("questions", "id >= ?", arrayOf("2000000")))
            database.writableDatabase.version = 7
        }

        val reopened = QuizStore(context, Certification.GenAi).shelf()
        assertEquals(80, reopened.bank.questions.size)
        assertEquals(setOf(question.chapter), reopened.read)
        assertEquals(session, reopened.practice)
        assertEquals(question, reopened.bank.byId[oldQuestionId])
        StudyDatabase(context, Certification.GenAi).use { database ->
            assertEquals(8, database.readableDatabase.version)
        }
    }

    @Test fun keepsProgressQuizExamAndHistoryInSeparateSqliteDatabases() {
        val ai = QuizStore(context)
        val genAi = QuizStore(context, Certification.GenAi)
        assertTrue(ai.setRead(1, true))
        assertTrue(genAi.setRead(2, true))
        val bankAi = ai.shelf().bank
        val bankGenAi = genAi.shelf().bank
        val question = bankAi.questions.first()
        val quiz = QuizSession.create(listOf(question)).copy(responses = mapOf(question.id to question.correct))
            .check(question).advance()
        assertTrue(ai.save(bankAi, quiz, question.id))
        val exam = requireNotNull(bankGenAi.exam).draw(bankGenAi, 60, 10_000L, Random(0))
        assertTrue(genAi.save(bankGenAi, exam, mode = QuizMode.Exam, now = 10_000L))

        val aiReopened = QuizStore(context).shelf(now = 20_000L)
        val genAiReopened = QuizStore(context, Certification.GenAi).shelf(now = 20_000L)
        assertEquals(270, aiReopened.bank.questions.size)
        assertEquals(setOf(1), aiReopened.read)
        assertEquals(quiz, aiReopened.practice)
        assertEquals(mapOf(question.id to true), aiReopened.answers)
        assertEquals(1, aiReopened.history.size)
        assertNull(aiReopened.exam)
        assertEquals(setOf(2), genAiReopened.read)
        assertNull(genAiReopened.practice)
        assertTrue(genAiReopened.answers.isEmpty())
        assertTrue(genAiReopened.history.isEmpty())
        assertEquals(exam, genAiReopened.exam)
    }
}
