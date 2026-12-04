package io.github.virlez.reviz;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.Assert.assertTrue;

public class RevisionJourneyTest {
    @Rule public final QuizScreenRule screen = new QuizScreenRule();
    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private final UiDevice device = UiDevice.getInstance(instrumentation);
    private Activity activity;

    @After public void close() {
        if (activity == null) return;
        instrumentation.runOnMainSync(activity::finish);
        instrumentation.waitForIdleSync();
        activity = null;
    }

    @Test public void opensGradesAndResumesAWeightedQuiz() throws Exception {
        cleanAndLaunch();
        screen.expect("Révise l’ISTQB® Test d’IA.");
        screen.click("Quiz");
        screen.expect("Composer un quiz");
        screen.click("Tous les chapitres");
        screen.click("3. Machine learning");
        screen.click("Mélanger les barèmes");
        screen.click("3 points");
        screen.click("Démarrer le quiz");
        screen.expect("Sélectionne trois réponses.");
        screen.click("Calculatrice");
        for (String key : new String[]{"1", "8", "÷", "3", "0", "="}) screen.click(key);
        screen.expect("0,6");
        device.pressBack();

        screen.select(0);
        screen.awaitSelected(0);
        device.pressBack();
        screen.expect("Session en cours");
        device.pressBack();
        screen.expect("Révise l’ISTQB® Test d’IA.");
        close();

        launch();
        screen.click("Quiz");
        screen.click("Reprendre");
        screen.expect("Sélectionne trois réponses.");
        screen.awaitSelected(0);
        screen.select(2);
        screen.awaitSelected(2);
        screen.select(3);
        screen.click("Valider la réponse");
        screen.click("Voir le bilan");
        screen.expect("3/3 points");
        device.pressBack();
        screen.expect("Composer un quiz");
        device.pressBack();
        screen.click("Ma progression");
        screen.expect("3/3 points");
    }

    @Test public void runsAndSubmitsTheNativeOfficialExam() throws Exception {
        cleanAndLaunch();
        screen.click("Examen");
        screen.expect("29/44");
        screen.expect("60 min");
        screen.click("Temps majoré de 25 % (75 min)");
        screen.expect("75 min");
        screen.click("Démarrer l’examen");
        screen.expect("Question 1 sur 40");
        screen.assertClock();
        screen.click("Questions · 0/40");
        screen.click("3");
        screen.expect("Question 3 sur 40");
        screen.click("Précédente");
        screen.expect("Question 2 sur 40");
        device.pressBack();
        screen.expect("Session en cours");
        screen.click("Reprendre");
        screen.expect("Question 2 sur 40");
        screen.click("Rendre l’examen");
        screen.expect("Il reste 40 questions incomplètes.");
        screen.click("Rendre");
        screen.expect("0/44 points");
        screen.expect("Seuil de réussite à travailler");
        device.pressBack();
        screen.expect("Dernier résultat");
        device.pressBack();
        screen.click("Ma progression");
        screen.expect("0/44 points");
    }

    @Test public void findsAChapterAndRecalculatesTheConfusionMatrix() {
        cleanAndLaunch();
        screen.click("Fiches");
        screen.replaceSearch("matrice de confusion");
        screen.click("Machine learning");
        screen.scrollAndClick("Matrice de confusion et quatre formules");
        screen.scrollAndClick("Rappel", true);
        screen.scrollAndExpect("18 ÷ (18 + 4) ≈ 81,8", true);
        screen.scrollAndClick("Marquer comme lu");
        screen.scrollAndExpect("Chapitre lu", false);
        screen.click("Ma progression");
        screen.expect("1/7");
    }

    @Test public void opensGenAiRevisionAndKeepsBothCertificationSessionsSeparate() throws Exception {
        cleanAndLaunch();
        screen.click("CT-GenAI v1.1");
        screen.expect("Révise l’ISTQB® Tester avec l’IA générative.");
        screen.scrollAndExpect("Syllabus officiel v1.1 (FR)", false);
        screen.scrollAndExpect("Sujet A officiel (EN)", false);
        screen.scrollAndExpect("Corrigé A officiel (EN)", false);
        screen.scrollAndExpect("Sujet ASTQB/AT*SQA (EN)", false);
        screen.scrollAndExpect("Corrigé ASTQB/AT*SQA (EN)", false);
        screen.click("Quiz");
        screen.scrollAndClick("Démarrer le quiz");
        screen.select(0);
        screen.awaitSelected(0);
        device.pressBack();
        screen.expect("Session en cours");
        device.pressBack();
        screen.click("Examen");
        screen.expect("30/46");
        screen.expect("60 min");
        screen.scrollAndExpect("Tirage de 40 questions parmi 80 selon les quotas par objectif.", false);
        screen.scrollAndClick("Démarrer l’examen");
        screen.expect("Question 1 sur 40");
        device.pressBack();
        screen.expect("Session en cours");
        device.pressBack();
        screen.scrollAndExpect("Révise l’ISTQB® Tester avec l’IA générative.", false);
        screen.click("CT-AI v2.0");
        screen.expect("Révise l’ISTQB® Test d’IA.");
        screen.click("Examen");
        screen.expect("29/44");
        device.pressBack();
        screen.click("CT-GenAI v1.1");
        screen.expect("Révise l’ISTQB® Tester avec l’IA générative.");
        screen.awaitIdle();
        close();
        launch();
        screen.expect("Révise l’ISTQB® Tester avec l’IA générative.");
        screen.click("Quiz");
        screen.click("Reprendre");
        screen.awaitSelected(0);
    }

    @Test public void fitsBothGuidesAndNavigationOnACompactDisplayWithLargeText() throws Exception {
        String previousFont = device.executeShellCommand("settings get system font_scale").trim();
        try {
            device.executeShellCommand("wm size 320x760");
            device.executeShellCommand("wm density 160");
            device.executeShellCommand("settings put system font_scale 1.5");
            cleanAndLaunch();
            screen.expect("Révise l’ISTQB® Test d’IA.");
            var config = activity.getResources().getConfiguration();
            assertTrue("La largeur compacte n’est pas appliquée : " + config.screenWidthDp, config.screenWidthDp <= 320);
            assertTrue("Le texte agrandi n’est pas appliqué : " + config.fontScale, config.fontScale >= 1.49f);
            screen.assertCompactNavigation();
            readCompactGuide("study-guide-ai-v2.json", config.screenWidthDp);

            screen.scrollAndClick("CT-GenAI v1.1");
            screen.expect("Révise l’ISTQB® Tester avec l’IA générative.");
            screen.assertCompactNavigation();
            readCompactGuide("study-guide-genai-v1-1.json", config.screenWidthDp);
        } finally {
            close();
            device.executeShellCommand("wm size reset");
            device.executeShellCommand("wm density reset");
            if (previousFont.matches("[0-9]+(\\.[0-9]+)?")) {
                device.executeShellCommand("settings put system font_scale " + previousFont);
            } else {
                device.executeShellCommand("settings delete system font_scale");
            }
        }
    }

    private void readCompactGuide(String asset, int viewport) throws Exception {
        JSONObject data;
        try (var stream = instrumentation.getTargetContext().getAssets().open(asset)) {
            data = new JSONObject(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        }
        JSONArray chapters = data.getJSONArray("chapters");
        JSONObject chapter = chapters.getJSONObject(0);
        JSONArray sections = chapter.getJSONArray("sections");
        int section = 0;
        while (section < sections.length() && !sections.getJSONObject(section).has("diagram")) section++;
        assertTrue("Ce chapitre doit proposer un schéma", section < sections.length());
        JSONArray nodes = sections.getJSONObject(section).getJSONObject("diagram").getJSONArray("nodes");

        screen.click("Fiches");
        screen.scrollTagClick("study-chapter-" + chapter.getInt("id"));
        screen.scrollTagClick("guide-section-" + section);
        screen.assertTouchTarget("guide-section-" + section);
        screen.assertTagReadable("guide-paragraph-0", viewport);
        screen.assertTagReadable("guide-diagram-title", viewport);
        for (int i = 0; i < nodes.length(); i++) screen.assertTagReadable("guide-diagram-detail-" + i, viewport);
        screen.assertTagReadable("guide-diagram-caption", viewport);
        screen.assertTagHidden("guide-recall-answer-0");
        screen.scrollTagClick("guide-recall-toggle-0");
        screen.assertTagReadable("guide-recall-answer-0", viewport);
    }

    private void cleanAndLaunch() {
        var context = instrumentation.getTargetContext();
        context.deleteDatabase("reviz.db");
        context.deleteDatabase("reviz-ct-genai.db");
        context.getSharedPreferences("reviz_preferences", android.content.Context.MODE_PRIVATE).edit().clear().commit();
        launch();
    }

    private void launch() {
        Intent intent = new Intent(instrumentation.getTargetContext(), MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        activity = instrumentation.startActivitySync(intent);
    }
}
