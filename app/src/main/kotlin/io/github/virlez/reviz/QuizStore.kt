package io.github.virlez.reviz

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal class QuizStore(context: Context) {
    private val context = context.applicationContext

    fun load(): Pair<QuizBank, QuizSession?> = StudyDatabase(context).use { database ->
        val content = JSONObject(database.content())
        val chapters = content.getJSONArray("chapters").items { getJSONObject(it) }.map {
            QuizChapter(it.getInt("id"), it.getString("short"))
        }
        val questions = content.getJSONArray("questions").items { getJSONObject(it) }.map {
            QuizQuestion(
                it.getInt("id"), it.getInt("chapter"), it.getString("objective"), it.getString("level"),
                it.getInt("points"), it.getString("prompt"), it.getJSONArray("choices").items { getString(it) },
                it.getJSONArray("correct").items { getInt(it) }.toSet(), it.getString("explanation"),
                it.optBoolean("calculator"), it.optJSONObject("inspiration")?.getString("set")
            )
        }
        val bank = QuizBank(chapters, questions)
        val session = JSONObject(database.load()).optJSONObject("entrainement")?.toSession(bank)
        bank to session
    }

    fun save(bank: QuizBank, session: QuizSession, checkedAnswer: Int? = null): Boolean = StudyDatabase(context).use { database ->
        database.editProgress { snapshot ->
            val previous = snapshot.optJSONObject("entrainement")
            if (checkedAnswer != null) {
                val answers = snapshot.optJSONObject("answers") ?: JSONObject().also { snapshot.put("answers", it) }
                answers.put(checkedAnswer.toString(), bank.byId.getValue(checkedAnswer).correct == session.responses[checkedAnswer])
            }
            if (session.finished && previous?.optBoolean("finished") != true) {
                val score = session.score(bank)
                val previousHistory = snapshot.optJSONArray("history") ?: JSONArray()
                val history = JSONArray().put(JSONObject()
                    .put("mode", "entrainement").put("date", System.currentTimeMillis()).put("count", session.entries.size)
                    .put("points", score.points).put("total", score.total)
                    .put("correct", score.correct).put("answered", score.answered))
                for (index in 0 until minOf(previousHistory.length(), 29)) history.put(previousHistory.get(index))
                snapshot.put("history", history)
            }
            snapshot.put("entrainement", session.toJson())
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
        optBoolean("finished")
    )
}

private fun QuizSession.toJson() = JSONObject().apply {
    put("entries", JSONArray(entries.map { JSONObject().put("id", it.id).put("order", JSONArray(it.order)) }))
    put("position", position)
    put("responses", JSONObject().apply {
        for ((id, values) in responses) put(id.toString(), JSONArray(values.sorted()))
    })
    put("checked", JSONObject().apply { for (id in checked) put(id.toString(), true) })
    put("deadline", JSONObject.NULL)
    put("finished", finished)
    put("expired", false)
}

private fun <T> JSONArray.items(read: JSONArray.(Int) -> T): List<T> =
    List(length()) { read(it) }
