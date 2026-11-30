package io.github.virlez.reviz

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class QuizTest {
    private val questions = (1..9).map { id ->
        val points = (id - 1) % 3 + 1
        QuizQuestion(id, if (id < 7) 3 else 4, "3.3.1", "K3", points, "Énoncé",
            List(points + 3) { "Choix $it" }, (0 until points).toSet(), "Corrigé", true, if (id < 7) "a" else "b")
    }
    private val bank = QuizBank(emptyList(), questions)

    @Test fun filtersAndDrawsDistinctQuestionsFromEachAvailableWeight() {
        val pool = bank.filter(3, "a")
        val session = QuizSession.draw(pool, 5, Random(42))
        assertEquals(5, session.entries.map { it.id }.toSet().size)
        assertEquals(setOf(1, 2, 3), session.entries.map { bank.byId.getValue(it.id).points }.toSet())
        for (entry in session.entries) {
            assertEquals(bank.byId.getValue(entry.id).choices.indices.toList(), entry.order.sorted())
        }
        assertEquals(listOf(3, 6), bank.filter(3, "a", 3).map { it.id })
        assertEquals(listOf(1), quizCounts(1))
        assertEquals(listOf(5, 10, 20, 40), quizCounts(40))
        assertTrue(quizCounts(0).isEmpty())
    }

    @Test fun checksOnlyCompleteSelectionsAndAwardsAllPointsOrZero() {
        val q = questions[2]
        var session = QuizSession.create(listOf(q)).toggle(q, 0).toggle(q, 1)
        assertEquals(session, session.check(q))
        assertEquals(session, session.advance())
        session = session.toggle(q, 3)
        assertEquals(session, session.toggle(q, 2))
        val wrong = session.check(q).advance()
        assertTrue(wrong.finished)
        assertEquals(QuizScore(0, 1, 0, 3), wrong.score(bank))
        assertEquals(listOf(q), wrong.missed(bank))
        val right = session.toggle(q, 3).toggle(q, 2).check(q).advance()
        assertEquals(QuizScore(1, 1, 3, 3), right.score(bank))
        assertEquals(right, right.toggle(q, 0))
    }

    @Test fun supportsDecimalNotationDivisionAndPercentages() {
        assertEquals(0.6, evaluateQuizCalculation("18 ÷ 30"), 0.000001)
        assertEquals(28.0, evaluateQuizCalculation("35 × 80%"), 0.000001)
        assertEquals(10.0, evaluateQuizCalculation("-(2 + 3) × -2"), 0.000001)
        assertEquals(1.0, evaluateQuizCalculation("8 ÷ 4 ÷ 2"), 0.000001)
        assertEquals(3.375, evaluateQuizCalculation(",25 + 1,125 + 2."), 0.000001)
        assertEquals("10", CalculatorState("(2+3)*2").enter("=").display)
        assertEquals("0,6", CalculatorState("18/30").enter("=").display)
        assertThrows(IllegalArgumentException::class.java) { evaluateQuizCalculation("18%30") }
        assertThrows(IllegalArgumentException::class.java) { evaluateQuizCalculation("1 ÷ 0") }
    }
}
