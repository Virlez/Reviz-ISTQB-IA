package io.github.virlez.reviz;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.SQLiteMode;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public class StudyDatabaseTest {
    private static final String SESSION = """
            {"read":[3],"answers":{"19":true},"history":[{"mode":"entrainement","points":3,"total":5}],
            "entrainement":{"entries":[{"id":19,"order":[3,0,1,2]}],"position":0,"responses":{"19":[3]},"finished":false}}
            """;
    private Context context;

    @Before public void reset() {
        context = RuntimeEnvironment.getApplication();
        context.deleteDatabase("reviz.db");
    }

    @Test public void freshInstallExposesBundledContentAndEnforcesRelations() throws Exception {
        try (StudyDatabase database = new StudyDatabase(context);
                var seed = context.getAssets().open("study-content.json")) {
            JSONObject expected = new JSONObject(new String(seed.readAllBytes(), StandardCharsets.UTF_8));
            JSONObject actual = new JSONObject(database.content());
            assertEquals(expected.getJSONArray("chapters").toString(), actual.getJSONArray("chapters").toString());
            assertEquals(expected.getJSONArray("questions").toString(), actual.getJSONArray("questions").toString());
            assertEquals(expected.getJSONObject("exam").toString(), actual.getJSONObject("exam").toString());
            assertEquals(expected.getString("officialUrl"), actual.getString("officialUrl"));
            assertEquals("{}", database.load());

            ContentValues orphan = new ContentValues();
            orphan.put("id", 999);
            orphan.put("chapter_id", 999);
            orphan.put("level", "K2");
            orphan.put("content", "{}");
            assertThrows(SQLiteConstraintException.class,
                    () -> database.getWritableDatabase().insertOrThrow("questions", null, orphan));
        }
    }

    @Test public void replacesProgressAndRejectsAnInvalidSnapshotWithoutLosingTheLastOne() {
        try (StudyDatabase database = new StudyDatabase(context)) {
            assertTrue(database.save(SESSION));
            assertTrue(database.save("{\"read\":[2,3]}"));
            assertFalse(database.save("{"));
            assertFalse(database.save("[]"));
        }
        try (StudyDatabase database = new StudyDatabase(context)) {
            assertEquals("{\"read\":[2,3]}", database.load());
        }
    }

    @Test public void importsContentFromEveryOlderSchemaAndRetainsSessionsAndHistory() throws Exception {
        // Les versions 1 à 8 utilisent les mêmes tables. La fixture place un contenu ancien et un état utilisateur.
        for (int version = 1; version < 9; version++) {
            context.deleteDatabase("reviz.db");
            try (SQLiteDatabase legacy = context.openOrCreateDatabase("reviz.db", Context.MODE_PRIVATE, null)) {
                legacy.execSQL("CREATE TABLE chapters (id INTEGER PRIMARY KEY, content TEXT NOT NULL)");
                legacy.execSQL("CREATE TABLE questions (id INTEGER PRIMARY KEY, chapter_id INTEGER NOT NULL "
                        + "REFERENCES chapters(id), level TEXT NOT NULL CHECK (level IN ('K2', 'K3')), content TEXT NOT NULL)");
                legacy.execSQL("CREATE TABLE settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)");
                legacy.execSQL("CREATE TABLE study_state (id INTEGER PRIMARY KEY CHECK (id = 1), snapshot TEXT NOT NULL)");
                legacy.execSQL("INSERT INTO chapters VALUES (3, '{}')");
                legacy.execSQL("INSERT INTO questions VALUES (19, 3, 'K3', '{\"id\":19}')");
                legacy.execSQL("INSERT INTO study_state VALUES (1, ?)", new Object[]{SESSION});
                legacy.setVersion(version);
            }
            try (StudyDatabase database = new StudyDatabase(context)) {
                assertEquals("Version source " + version, SESSION, database.load());
                assertEquals(9, database.getReadableDatabase().getVersion());
                JSONObject content = new JSONObject(database.content());
                assertEquals(7, content.getJSONArray("chapters").length());
                assertTrue(content.getJSONArray("chapters").getJSONObject(0).toString().contains("Frontier AI"));
                var questions = content.getJSONArray("questions");
                assertEquals(270, questions.length());
                assertEquals(19, questions.getJSONObject(18).getInt("id"));
                assertTrue(questions.getJSONObject(18).getString("prompt").length() > 10);
                assertEquals(3, questions.getJSONObject(269).getInt("points"));
            }
            try (StudyDatabase reopened = new StudyDatabase(context)) {
                assertEquals(SESSION, reopened.load());
            }
        }
    }
}
