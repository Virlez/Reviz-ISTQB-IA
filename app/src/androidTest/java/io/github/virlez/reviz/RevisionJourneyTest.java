package io.github.virlez.reviz;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.view.ViewGroup;
import android.webkit.WebView;

import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.After;
import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

public class RevisionJourneyTest {
    private final Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
    private Activity activity;
    private WebView web;

    @After public void close() {
        if (activity == null) return;
        instrumentation.runOnMainSync(activity::finish);
        instrumentation.waitForIdleSync();
        activity = null;
    }

    @Test public void gradesAWeightedQuizAndRestoresItInARealWebView() throws Exception {
        instrumentation.getTargetContext().deleteDatabase("reviz.db");
        launch();
        await("location.origin === 'https://appassets.androidplatform.net' && !!window.RevizDatabase "
                + "&& document.querySelector('#screen').textContent.includes('270 questions')");
        click("a[href='#entrainement']");
        await("!!document.querySelector('#practice-chapter')");
        select("practice-chapter", "3");
        select("practice-points", "3");
        click("[data-action='start-practice']");
        await("document.querySelector('legend')?.textContent.includes('trois réponses')");
        click("[data-action='open-calculator']");
        await("document.querySelector('#calculator').open");
        instrumentation.runOnMainSync(activity::onBackPressed);
        await("!document.querySelector('#calculator').open && location.hash === '#session/entrainement'");
        click("input[name='answer'][value='0']");
        await("JSON.parse(RevizDatabase.load()).entrainement.responses[262]?.includes(0)");
        close();

        launch();
        await("!!document.querySelector('a[href=\"#entrainement\"]')");
        click("a[href='#entrainement']");
        await("!!document.querySelector('a[href=\"#session/entrainement\"]')");
        click("a[href='#session/entrainement']");
        await("document.querySelector(\"input[name='answer'][value='0']\")?.checked");
        click("input[name='answer'][value='2']");
        await("document.querySelector(\"[data-action='check-answer']\").disabled");
        click("input[name='answer'][value='3']");
        click("[data-action='check-answer']");
        await("document.querySelector('#feedback')?.textContent.includes('3/3 points')");
        click("[data-action='next-question']");
        await("document.querySelector('.score')?.textContent === '3/3 points'");
    }

    @Test public void submitsTheOfficialExamAndRecordsItsScore() throws Exception {
        instrumentation.getTargetContext().deleteDatabase("reviz.db");
        launch();
        await("!!document.querySelector('a[href=\"#examen\"]')");
        click("a[href='#examen']");
        await("!!document.querySelector('#extra-time')");
        click("#extra-time");
        await("document.querySelector('#mock-metrics').textContent.includes('75 min')");
        click("[data-action='start-mock']");
        await("document.querySelectorAll('.question-map button').length === 40");
        click("[data-action='next-question']");
        await("document.querySelector('.session-header').textContent.includes('Question 2 sur 40')");
        click("[data-action='finish-mock']");
        await("document.querySelector('#confirmation').open");
        click("[data-dialog='confirm']");
        await("document.querySelector('.score')?.textContent === '0/44 points'");
        await("JSON.parse(RevizDatabase.load()).history[0]?.total === 44");
    }

    private void launch() {
        Intent intent = new Intent(instrumentation.getTargetContext(), MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        activity = instrumentation.startActivitySync(intent);
        instrumentation.runOnMainSync(() -> {
            ViewGroup root = activity.findViewById(android.R.id.content);
            web = (WebView) ((ViewGroup) root.getChildAt(0)).getChildAt(0);
        });
    }

    private void click(String selector) throws InterruptedException {
        assertEquals("true", evaluate("(() => { const element = document.querySelector("
                + org.json.JSONObject.quote(selector) + "); if (!element) return false; element.click(); return true; })()"));
    }

    private void select(String id, String value) throws InterruptedException {
        assertEquals("true", evaluate("(() => { const element = document.getElementById('"
                + id + "'); element.value = '" + value
                + "'; element.dispatchEvent(new Event('change', {bubbles:true})); return element.value === '"
                + value + "'; })()"));
    }

    private void await(String expression) throws InterruptedException {
        long deadline = SystemClock.uptimeMillis() + 12_000;
        do {
            if ("true".equals(evaluate("Boolean(" + expression + ")"))) return;
            SystemClock.sleep(100);
        } while (SystemClock.uptimeMillis() < deadline);
        fail("Condition WebView non atteinte : " + expression + " · URL : " + evaluate("location.href"));
    }

    private String evaluate(String script) throws InterruptedException {
        var result = new AtomicReference<String>();
        var finished = new CountDownLatch(1);
        instrumentation.runOnMainSync(() -> web.evaluateJavascript(script, value -> {
            result.set(value);
            finished.countDown();
        }));
        assertTrue("La WebView doit répondre au script", finished.await(5, TimeUnit.SECONDS));
        return result.get();
    }
}
