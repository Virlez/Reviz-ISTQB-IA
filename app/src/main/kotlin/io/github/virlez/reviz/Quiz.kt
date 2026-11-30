package io.github.virlez.reviz

import kotlin.random.Random

internal data class QuizQuestion(
    val id: Int,
    val chapter: Int,
    val objective: String,
    val level: String,
    val points: Int,
    val prompt: String,
    val choices: List<String>,
    val correct: Set<Int>,
    val explanation: String,
    val calculator: Boolean,
    val series: String?
)

internal data class QuizChapter(val id: Int, val title: String)

internal data class QuizBank(val chapters: List<QuizChapter>, val questions: List<QuizQuestion>) {
    val byId = questions.associateBy { it.id }

    fun filter(chapter: Int = 0, series: String = "", points: Int = 0) = questions.filter {
        (chapter == 0 || it.chapter == chapter) &&
            (series.isEmpty() || it.series == series) &&
            (points == 0 || it.points == points)
    }
}

internal data class QuizEntry(val id: Int, val order: List<Int>)
internal data class QuizScore(val correct: Int, val answered: Int, val points: Int, val total: Int)

internal data class QuizSession(
    val entries: List<QuizEntry>,
    val position: Int = 0,
    val responses: Map<Int, Set<Int>> = emptyMap(),
    val checked: Set<Int> = emptySet(),
    val finished: Boolean = false
) {
    val entry get() = entries[position]

    fun toggle(question: QuizQuestion, answer: Int): QuizSession {
        if (finished || question.id != entry.id || question.id in checked || answer !in question.choices.indices) return this
        val selected = responses[question.id].orEmpty()
        val next = when {
            question.correct.size == 1 -> setOf(answer)
            answer in selected -> selected - answer
            selected.size < question.correct.size -> selected + answer
            else -> return this
        }
        return copy(responses = responses + (question.id to next))
    }

    fun check(question: QuizQuestion): QuizSession {
        if (finished || question.id != entry.id || responses[question.id]?.size != question.correct.size) return this
        return copy(checked = checked + question.id)
    }

    fun advance(): QuizSession = when {
        finished || entry.id !in checked -> this
        position == entries.lastIndex -> copy(finished = true)
        else -> copy(position = position + 1)
    }

    fun score(bank: QuizBank): QuizScore {
        var correct = 0
        var answered = 0
        var points = 0
        var total = 0
        for ((id) in entries) {
            val question = bank.byId.getValue(id)
            val selected = responses[id].orEmpty()
            total += question.points
            if (selected.size == question.correct.size) answered++
            if (selected == question.correct) {
                correct++
                points += question.points
            }
        }
        return QuizScore(correct, answered, points, total)
    }

    fun missed(bank: QuizBank) = entries.map { bank.byId.getValue(it.id) }
        .filter { it.correct != responses[it.id].orEmpty() }

    companion object {
        fun draw(pool: List<QuizQuestion>, count: Int, random: Random = Random.Default): QuizSession {
            val firstByPoints = linkedMapOf<Int, QuizQuestion>()
            val extras = mutableListOf<QuizQuestion>()
            for (question in pool.shuffled(random)) {
                if (firstByPoints.putIfAbsent(question.points, question) != null) extras += question
            }
            return create((firstByPoints.values + extras).take(count).shuffled(random), random)
        }

        fun create(questions: List<QuizQuestion>, random: Random = Random.Default) =
            QuizSession(questions.map { QuizEntry(it.id, it.choices.indices.shuffled(random)) })
    }
}

internal fun quizCounts(available: Int): List<Int> =
    if (available == 0) emptyList() else listOf(5, 10, 20).filter { it < available } + available
