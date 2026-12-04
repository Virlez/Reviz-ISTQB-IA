package io.github.virlez.reviz

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

class StudyDatabase @JvmOverloads internal constructor(
    context: Context,
    private val certification: Certification = Certification.Ai
) :
    SQLiteOpenHelper(context, certification.databaseName, null, certification.databaseVersion) {
    private val appContext = context.applicationContext

    override fun onConfigure(database: SQLiteDatabase) {
        database.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(database: SQLiteDatabase) {
        database.execSQL("CREATE TABLE chapters (id INTEGER PRIMARY KEY, content TEXT NOT NULL)")
        val levels = if (certification == Certification.GenAi) "'K1', 'K2', 'K3'" else "'K2', 'K3'"
        database.execSQL("CREATE TABLE questions (id INTEGER PRIMARY KEY, chapter_id INTEGER NOT NULL "
            + "REFERENCES chapters(id), level TEXT NOT NULL CHECK (level IN ($levels)), content TEXT NOT NULL)")
        database.execSQL("CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
        database.execSQL("CREATE TABLE study_state (id INTEGER PRIMARY KEY CHECK (id = 1), snapshot TEXT NOT NULL)")
        installStudyContent(database)
    }

    override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion >= 1 && oldVersion < newVersion && newVersion == certification.databaseVersion) {
            installStudyContent(database)
            return
        }
        throw IllegalStateException("Migration SQLite indisponible pour la version $newVersion")
    }

    private fun installStudyContent(database: SQLiteDatabase) {
        try {
            val seed = readAsset(certification.seedFile)
            val guide = readAsset(certification.guideFile)
            val chapters = seed.getJSONArray("chapters")
            val chapterIds = List(chapters.length()) { chapters.getJSONObject(it).getInt("id") }.toSet()
            check(parseStudyGuides(guide).keys == chapterIds) { "Le guide doit couvrir tout le parcours." }
            for (index in 0 until chapters.length()) {
                val chapter = chapters.getJSONObject(index)
                val row = ContentValues().apply {
                    put("id", chapter.getInt("id"))
                    put("content", chapter.toString())
                }
                writeContentRow(database, "chapters", row)
            }

            val questions = seed.getJSONArray("questions")
            for (index in 0 until questions.length()) {
                val question = questions.getJSONObject(index)
                val row = ContentValues().apply {
                    put("id", question.getInt("id"))
                    put("chapter_id", question.getInt("chapter"))
                    put("level", question.getString("level"))
                    put("content", question.toString())
                }
                writeContentRow(database, "questions", row)
            }

            writeSetting(database, "officialUrl", seed.getString("officialUrl"))
            writeSetting(database, "exam", seed.getJSONObject("exam").toString())
            writeSetting(database, "studyGuide", guide.toString())
        } catch (exception: Exception) {
            when (exception) {
                is IOException, is JSONException ->
                    throw IllegalStateException("Impossible d’initialiser le contenu de Réviz.", exception)
                else -> throw exception
            }
        }
    }

    @Throws(JSONException::class)
    fun content(): String {
        val database = readableDatabase
        return JSONObject().apply {
            put("chapters", readEntries(database, "chapters"))
            put("questions", readEntries(database, "questions"))
            put("officialUrl", readSetting(database, "officialUrl"))
            put("exam", JSONObject(readSetting(database, "exam")))
        }.toString()
    }

    internal fun guide(): Map<Int, StudyGuide> =
        parseStudyGuides(JSONObject(readSetting(readableDatabase, "studyGuide")))

    fun load(): String {
        return readableDatabase.rawQuery("SELECT snapshot FROM study_state WHERE id = 1", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else "{}"
        }
    }

    fun save(snapshot: String): Boolean {
        return try {
            JSONObject(snapshot)
            val row = ContentValues().apply {
                put("id", 1)
                put("snapshot", snapshot)
            }
            writableDatabase.replaceOrThrow("study_state", null, row)
            true
        } catch (exception: Exception) {
            if (exception !is JSONException && exception !is SQLiteException) throw exception
            Log.w(TAG, "La progression n’a pas pu être enregistrée.", exception)
            false
        }
    }

    internal fun editProgress(update: (JSONObject) -> Unit): Boolean {
        return try {
            val database = writableDatabase
            database.beginTransaction()
            try {
                val snapshot = JSONObject(load())
                update(snapshot)
                if (!save(snapshot.toString())) return false
                database.setTransactionSuccessful()
                true
            } finally {
                database.endTransaction()
            }
        } catch (exception: Exception) {
            if (exception !is JSONException && exception !is SQLiteException) throw exception
            Log.w(TAG, "La progression du quiz n’a pas pu être enregistrée.", exception)
            false
        }
    }

    private fun readAsset(name: String): JSONObject =
        appContext.assets.open(name).bufferedReader(Charsets.UTF_8).use { reader ->
            JSONObject(reader.readText())
        }

    private companion object {
        const val TAG = "RevizDatabase"

        fun writeContentRow(database: SQLiteDatabase, table: String, row: ContentValues) {
            if (database.update(table, row, "id = ?", arrayOf(row.getAsString("id"))) == 0) {
                database.insertOrThrow(table, null, row)
            }
        }

        fun writeSetting(database: SQLiteDatabase, key: String, value: String) {
            val row = ContentValues().apply {
                put("key", key)
                put("value", value)
            }
            database.replaceOrThrow("settings", null, row)
        }

        fun readSetting(database: SQLiteDatabase, key: String): String {
            database.rawQuery("SELECT value FROM settings WHERE key = ?", arrayOf(key)).use { cursor ->
                if (cursor.moveToFirst()) return cursor.getString(0)
            }
            throw IllegalStateException("Paramètre de révision absent : $key")
        }

        fun readEntries(database: SQLiteDatabase, table: String): JSONArray {
            val entries = JSONArray()
            database.query(table, arrayOf("content"), null, null, null, null, "id").use { cursor ->
                while (cursor.moveToNext()) entries.put(JSONObject(cursor.getString(0)))
            }
            return entries
        }
    }
}
