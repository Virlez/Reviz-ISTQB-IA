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
    val series: String?,
    val practiceOnly: Boolean = false
)

internal data class QuizChapter(
    val id: Int, val short: String, val title: String, val description: String,
    val introduction: String, val takeaway: String, val pages: String,
    val topics: List<StudyTopic>, val cards: List<StudyCard>, val guide: StudyGuide? = null
)

internal data class StudyTopic(val section: String, val title: String, val paragraphs: List<String>)
internal data class StudyCard(val section: String, val title: String, val points: List<String>,
    val example: String, val pitfall: String, val visual: String)

internal enum class QuizMode(val key: String, val title: String) {
    Practice("entrainement", "Quiz corrigé"), Exam("examen", "Examen blanc")
}

internal data class ExamRules(
    val minutes: Int,
    val extendedMinutes: Int,
    val passing: Int,
    val distribution: List<List<Int>>,
    val objectives: Map<String, Int> = emptyMap()
) {
    private val levels get() = if (distribution.firstOrNull()?.size == 3) listOf("K1", "K2", "K3") else listOf("K2", "K3")
    val count get() = distribution.sumOf { it.sum() }
    val total get() = distribution.sumOf { counts ->
        levels.zip(counts).sumOf { (level, count) -> (if (level == "K3") 2 else 1) * count }
    }

    fun draw(bank: QuizBank, duration: Int, now: Long, random: Random = Random.Default): QuizSession {
        val selected = if (objectives.isNotEmpty()) {
            val byObjective = bank.questions.filterNot { it.practiceOnly }.groupBy { it.objective }
            objectives.flatMap { (objective, count) ->
                val pool = byObjective[objective].orEmpty()
                check(pool.size >= count) { "Objectif sans assez de questions : $objective" }
                pool.shuffled(random).take(count)
            }
        } else distribution.flatMapIndexed { index, weights ->
            levels.zip(weights).flatMap { (level, count) ->
                val pool = bank.questions.filter { !it.practiceOnly && it.chapter == index + 1 && it.level == level }.shuffled(random)
                val groups = pool.groupBy { it.objective }.values
                (groups.map { it.first() } + pool.filter { question -> groups.none { it.first() == question } }).take(count)
            }
        }
        check(selected.size == count && selected.map { it.id }.distinct().size == count &&
            selected.sumOf { it.points } == total) { "Barème de simulation incompatible avec la banque." }
        return QuizSession.create(selected.shuffled(random), random).copy(deadline = now + duration * 60_000L)
    }
}

internal data class QuizBank(val chapters: List<QuizChapter>, val questions: List<QuizQuestion>, val exam: ExamRules? = null) {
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
    val finished: Boolean = false,
    val deadline: Long? = null,
    val expired: Boolean = false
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

    fun move(index: Int): QuizSession = if (finished || index !in entries.indices) this else copy(position = index)

    fun isDue(now: Long) = !finished && deadline?.let { now >= it } == true

    fun submit(expired: Boolean = false) = if (finished) this else copy(finished = true, expired = expired)

    fun secondsRemaining(now: Long): Long = (((deadline ?: now) - now).coerceAtLeast(0) + 999) / 1000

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
