package io.github.virlez.reviz;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Log;
import android.webkit.JavascriptInterface;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class StudyDatabase extends SQLiteOpenHelper {
    private static final String TAG = "RevizDatabase";
    private static final int DATABASE_VERSION = 7;
    private final Context context;

    StudyDatabase(Context context) {
        super(context, "reviz.db", null, DATABASE_VERSION);
        this.context = context.getApplicationContext();
    }

    @Override
    public void onConfigure(SQLiteDatabase database) {
        database.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase database) {
        database.execSQL("CREATE TABLE chapters (id INTEGER PRIMARY KEY, content TEXT NOT NULL)");
        database.execSQL("CREATE TABLE questions (id INTEGER PRIMARY KEY, chapter_id INTEGER NOT NULL "
                + "REFERENCES chapters(id), level TEXT NOT NULL CHECK (level IN ('K2', 'K3')), content TEXT NOT NULL)");
        database.execSQL("CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
        database.execSQL("CREATE TABLE study_state (id INTEGER PRIMARY KEY CHECK (id = 1), snapshot TEXT NOT NULL)");
        installStudyContent(database);
    }

    @Override
    public void onUpgrade(SQLiteDatabase database, int oldVersion, int newVersion) {
        if (oldVersion >= 1 && oldVersion < newVersion && newVersion == DATABASE_VERSION) {
            installStudyContent(database);
            return;
        }
        throw new IllegalStateException("Migration SQLite indisponible pour la version " + newVersion);
    }

    private void installStudyContent(SQLiteDatabase database) {
        try {
            JSONObject seed = readSeed();
            JSONArray chapters = seed.getJSONArray("chapters");
            for (int index = 0; index < chapters.length(); index++) {
                JSONObject chapter = chapters.getJSONObject(index);
                ContentValues row = new ContentValues();
                row.put("id", chapter.getInt("id"));
                row.put("content", chapter.toString());
                writeContentRow(database, "chapters", row);
            }

            JSONArray questions = seed.getJSONArray("questions");
            for (int index = 0; index < questions.length(); index++) {
                JSONObject question = questions.getJSONObject(index);
                ContentValues row = new ContentValues();
                row.put("id", question.getInt("id"));
                row.put("chapter_id", question.getInt("chapter"));
                row.put("level", question.getString("level"));
                row.put("content", question.toString());
                writeContentRow(database, "questions", row);
            }

            writeSetting(database, "officialUrl", seed.getString("officialUrl"));
            writeSetting(database, "exam", seed.getJSONObject("exam").toString());
        } catch (IOException | JSONException exception) {
            throw new IllegalStateException("Impossible d’initialiser le contenu de Réviz.", exception);
        }
    }

    @JavascriptInterface
    public String content() throws JSONException {
        SQLiteDatabase database = getReadableDatabase();
        JSONObject content = new JSONObject();
        content.put("chapters", readEntries(database, "chapters"));
        content.put("questions", readEntries(database, "questions"));
        content.put("officialUrl", readSetting(database, "officialUrl"));
        content.put("exam", new JSONObject(readSetting(database, "exam")));
        return content.toString();
    }

    @JavascriptInterface
    public String load() {
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT snapshot FROM study_state WHERE id = 1", null)) {
            return cursor.moveToFirst() ? cursor.getString(0) : "{}";
        }
    }

    @JavascriptInterface
    public boolean save(String snapshot) {
        try {
            new JSONObject(snapshot);
            ContentValues row = new ContentValues();
            row.put("id", 1);
            row.put("snapshot", snapshot);
            getWritableDatabase().replaceOrThrow("study_state", null, row);
            return true;
        } catch (JSONException | SQLiteException exception) {
            Log.w(TAG, "La progression n’a pas pu être enregistrée.", exception);
            return false;
        }
    }

    private JSONObject readSeed() throws IOException, JSONException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getAssets().open("study-content.json"), StandardCharsets.UTF_8))) {
            StringBuilder contents = new StringBuilder();
            char[] buffer = new char[4096];
            int count;
            while ((count = reader.read(buffer)) != -1) {
                contents.append(buffer, 0, count);
            }
            return new JSONObject(contents.toString());
        }
    }

    private static void writeContentRow(SQLiteDatabase database, String table, ContentValues row) {
        if (database.update(table, row, "id = ?", new String[]{row.getAsString("id")}) == 0) {
            database.insertOrThrow(table, null, row);
        }
    }

    private static void writeSetting(SQLiteDatabase database, String key, String value) {
        ContentValues row = new ContentValues();
        row.put("key", key);
        row.put("value", value);
        database.replaceOrThrow("settings", null, row);
    }

    private static String readSetting(SQLiteDatabase database, String key) {
        try (Cursor cursor = database.rawQuery("SELECT value FROM settings WHERE key = ?",
                new String[]{key})) {
            if (cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        }
        throw new IllegalStateException("Paramètre de révision absent : " + key);
    }

    private static JSONArray readEntries(SQLiteDatabase database, String table) throws JSONException {
        JSONArray entries = new JSONArray();
        try (Cursor cursor = database.query(table, new String[]{"content"}, null, null, null, null, "id")) {
            while (cursor.moveToNext()) {
                entries.put(new JSONObject(cursor.getString(0)));
            }
        }
        return entries;
    }
}
