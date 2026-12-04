package io.github.virlez.reviz

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

internal data class StudyResult(val mode: QuizMode, val date: Long, val points: Int, val total: Int)
internal data class StudyShelf(
    val bank: QuizBank,
    val officialUrl: String,
    val read: Set<Int>,
    val answers: Map<Int, Boolean>,
    val history: List<StudyResult>,
    val practice: QuizSession?,
    val exam: QuizSession?
) {
    private val searchableChapters by lazy {
        bank.chapters.associate { chapter ->
            val content = listOf(chapter.title, chapter.description, chapter.introduction, chapter.takeaway) +
                chapter.topics.flatMap { listOf(it.section, it.title) + it.paragraphs } +
                chapter.cards.flatMap { listOf(it.section, it.title, it.example, it.pitfall) + it.points } +
                chapter.guide?.searchableText().orEmpty()
            chapter.id to fold(content.joinToString(" "))
        }
    }

    fun findChapters(query: String): List<QuizChapter> {
        val words = fold(query.trim()).split(Regex("\\s+")).filter { it.isNotEmpty() }
        return if (words.isEmpty()) bank.chapters else bank.chapters.filter { chapter ->
            words.all { it in searchableChapters.getValue(chapter.id) }
        }
    }

    private fun fold(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase()
}

internal class QuizStore(context: Context, private val certification: Certification = Certification.Ai) {
    private val context = context.applicationContext

    fun load(mode: QuizMode = QuizMode.Practice): Pair<QuizBank, QuizSession?> {
        val shelf = shelf(includeGuide = false)
        return shelf.bank to if (mode == QuizMode.Practice) shelf.practice else shelf.exam
    }

    fun shelf(now: Long = System.currentTimeMillis(), includeGuide: Boolean = true): StudyShelf =
        StudyDatabase(context, certification).use { database ->
        val content = JSONObject(database.content())
        val guides = if (includeGuide) database.guide() else emptyMap()
        val chapters = content.getJSONArray("chapters").items { getJSONObject(it) }.map { chapter ->
            QuizChapter(
                chapter.getInt("id"), chapter.getString("short"), chapter.getString("title"), chapter.getString("description"),
                chapter.getString("introduction"), chapter.getString("takeaway"), chapter.getString("pages"),
                chapter.getJSONArray("topics").items { getJSONArray(it) }.map {
                    StudyTopic(it.getString(0), it.getString(1), it.getJSONArray(2).items { getString(it) })
                },
                chapter.getJSONArray("revisionCards").items { getJSONObject(it) }.map {
                    StudyCard(it.getString("section"), it.getString("title"), it.getJSONArray("points").items { getString(it) },
                        it.getString("example"), it.optString("pitfall"), it.optString("visual"))
                },
                guide = guides[chapter.getInt("id")]
            )
        }
        val questions = content.getJSONArray("questions").items { getJSONObject(it) }.map {
            QuizQuestion(
                it.getInt("id"), it.getInt("chapter"), it.getString("objective"), it.getString("level"),
                it.getInt("points"), it.getString("prompt"), it.getJSONArray("choices").items { getString(it) },
                it.getJSONArray("correct").items { getInt(it) }.toSet(), it.getString("explanation"),
                it.optBoolean("calculator"), it.optJSONObject("inspiration")?.getString("set"), it.optBoolean("practiceOnly")
            )
        }
        val rules = content.getJSONObject("exam")
        val bank = QuizBank(chapters, questions, ExamRules(
            rules.getInt("minutes"), rules.getInt("extendedMinutes"), rules.getInt("passing"),
            rules.getJSONArray("distribution").items { getJSONArray(it).items { getInt(it) } },
            rules.optJSONObject("objectives")?.let { objectives ->
                objectives.keys().asSequence().associateWith { objectives.getInt(it) }
            }.orEmpty()
        ))
        var snapshot = JSONObject(database.load())
        var exam = snapshot.optJSONObject(QuizMode.Exam.key)?.toSession(bank)
        if (exam?.isDue(now) == true) {
            val expired = exam.submit(expired = true)
            if (save(bank, expired, mode = QuizMode.Exam, now = now)) {
                snapshot = JSONObject(database.load())
                exam = snapshot.optJSONObject(QuizMode.Exam.key)?.toSession(bank)
            }
        }
        val answers = snapshot.optJSONObject("answers") ?: JSONObject()
        StudyShelf(
            bank, content.getString("officialUrl"),
            snapshot.optJSONArray("read")?.items { getInt(it) }?.toSet().orEmpty(),
            answers.keys().asSequence().mapNotNull { key -> key.toIntOrNull()?.let { it to answers.optBoolean(key) } }.toMap(),
            snapshot.optJSONArray("history")?.items { getJSONObject(it) }.orEmpty().map {
                StudyResult(if (it.optString("mode") == QuizMode.Exam.key) QuizMode.Exam else QuizMode.Practice,
                    it.optLong("date"), it.optInt("points"), it.optInt("total"))
            },
            snapshot.optJSONObject(QuizMode.Practice.key)?.toSession(bank),
            exam
        )
    }

    fun setRead(chapter: Int, read: Boolean): Boolean = StudyDatabase(context, certification).use { database ->
        database.editProgress { snapshot ->
            val chapters = snapshot.optJSONArray("read")?.items { getInt(it) }.orEmpty().toSet()
            snapshot.put("read", JSONArray(if (read) chapters + chapter else chapters - chapter))
        }
    }

    fun save(
        bank: QuizBank, candidate: QuizSession, checkedAnswer: Int? = null,
        mode: QuizMode = QuizMode.Practice, now: Long = System.currentTimeMillis()
    ): Boolean = StudyDatabase(context, certification).use { database ->
        database.editProgress { snapshot ->
            val previous = snapshot.optJSONObject(mode.key)
            val savedExam = if (mode == QuizMode.Exam) previous?.toSession(bank) else null
            val sameExam = savedExam?.takeIf { it.deadline == candidate.deadline }
            if (sameExam?.finished == true) return@editProgress
            if (candidate.expired && sameExam == null) return@editProgress
            val session = if (sameExam?.isDue(now) == true) sameExam.submit(expired = true) else candidate
            val answers = snapshot.optJSONObject("answers") ?: JSONObject().also { snapshot.put("answers", it) }
            if (checkedAnswer != null) {
                answers.put(checkedAnswer.toString(), bank.byId.getValue(checkedAnswer).correct == session.responses[checkedAnswer])
            }
            if (session.finished && previous?.optBoolean("finished") != true) {
                if (mode == QuizMode.Exam) {
                    for ((id, selected) in session.responses) {
                        val question = bank.byId.getValue(id)
                        if (selected.size == question.correct.size) answers.put(id.toString(), selected == question.correct)
                    }
                }
                val score = session.score(bank)
                val previousHistory = snapshot.optJSONArray("history") ?: JSONArray()
                val history = JSONArray().put(JSONObject()
                    .put("mode", mode.key).put("date", now).put("count", session.entries.size)
                    .put("points", score.points).put("total", score.total)
                    .put("correct", score.correct).put("answered", score.answered))
                for (index in 0 until minOf(previousHistory.length(), 29)) history.put(previousHistory.get(index))
                snapshot.put("history", history)
            }
            snapshot.put(mode.key, session.toJson())
        }
    }
}

private fun JSONObject.toSession(bank: QuizBank): QuizSession? {
    val entries = optJSONArray("entries")?.items {
        val item = getJSONObject(it)
        QuizEntry(item.getInt("id"), item.getJSONArray("order").items { getInt(it) })
    } ?: return null
    if (entries.isEmpty() || entries.any { entry ->
            val question = bank.byId[entry.id]
            question == null || entry.order.sorted() != question.choices.indices.toList()
        }) return null
    val responses = optJSONObject("responses") ?: JSONObject()
    val checked = optJSONObject("checked") ?: JSONObject()
    return QuizSession(
        entries,
        optInt("position").coerceIn(entries.indices),
        entries.mapNotNull { entry ->
            responses.optJSONArray(entry.id.toString())?.let { entry.id to it.items { getInt(it) }.toSet() }
        }.toMap(),
        entries.map { it.id }.filter { checked.optBoolean(it.toString()) }.toSet(),
        optBoolean("finished"),
        if (isNull("deadline")) null else optLong("deadline"),
        optBoolean("expired")
    )
}

private fun QuizSession.toJson() = JSONObject().apply {
    put("entries", JSONArray(entries.map { JSONObject().put("id", it.id).put("order", JSONArray(it.order)) }))
    put("position", position)
    put("responses", JSONObject().apply {
        for ((id, values) in responses) put(id.toString(), JSONArray(values.sorted()))
    })
    put("checked", JSONObject().apply { for (id in checked) put(id.toString(), true) })
    put("deadline", deadline ?: JSONObject.NULL)
    put("finished", finished)
    put("expired", expired)
}

private fun <T> JSONArray.items(read: JSONArray.(Int) -> T): List<T> =
    List(length()) { read(it) }
