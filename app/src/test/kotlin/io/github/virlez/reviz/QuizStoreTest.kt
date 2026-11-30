package io.github.virlez.reviz

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class QuizStoreTest {
    @Test fun resumesJavascriptSessionAndPreservesExamAndHistory() {
        val context = RuntimeEnvironment.getApplication()
        context.deleteDatabase("reviz.db")
        val before = JSONObject("""
            {"read":[3],"answers":{"19":true},"history":[{"mode":"examen","points":27,"total":44}],
             "examen":{"deadline":70000,"position":5},"entrainement":{"entries":[{"id":262,"order":[5,4,3,2,1,0]}],
             "position":0,"responses":{"262":[0]},"checked":{},"deadline":null,"finished":false}}
        """.trimIndent())
        StudyDatabase(context).use { assertTrue(it.save(before.toString())) }
        val store = QuizStore(context)
        val (bank, legacy) = store.load()
        val question = bank.byId.getValue(262)
        assertEquals(setOf(0), legacy!!.responses[262])
        assertEquals(listOf(5, 4, 3, 2, 1, 0), legacy.entry.order)
        val checked = legacy.toggle(question, 2).toggle(question, 3).check(question)
        assertTrue(store.save(bank, checked, question.id))
        val finished = checked.advance()
        assertTrue(store.save(bank, finished))
        assertTrue(store.save(bank, finished))
        assertEquals(finished, store.load().second)
        val after = StudyDatabase(context).use { JSONObject(it.load()) }
        assertEquals(before.getJSONObject("examen").toString(), after.getJSONObject("examen").toString())
        assertEquals(before.getJSONArray("read").toString(), after.getJSONArray("read").toString())
        assertTrue(after.getJSONObject("answers").getBoolean("19"))
        assertTrue(after.getJSONObject("answers").getBoolean("262"))
        val history = after.getJSONArray("history")
        assertEquals(2, history.length())
        assertEquals(before.getJSONArray("history").getJSONObject(0).toString(), history.getJSONObject(1).toString())
        assertEquals(3, history.getJSONObject(0).getInt("points"))
    }
}
