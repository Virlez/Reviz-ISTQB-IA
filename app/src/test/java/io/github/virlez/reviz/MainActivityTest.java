package io.github.virlez.reviz;

import android.content.Intent;
import android.net.Uri;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35)
public class MainActivityTest {
    private static final String HOME = "https://appassets.androidplatform.net/assets/";
    private MainActivity activity;
    private WebView web;

    @Before public void launch() {
        activity = Robolectric.buildActivity(MainActivity.class).setup().get();
        ViewGroup root = activity.findViewById(android.R.id.content);
        web = (WebView) ((ViewGroup) root.getChildAt(0)).getChildAt(0);
    }

    @Test public void opensTheLocalPageAndExposesTheOfflineJavascriptContract() throws Exception {
        var shadow = shadowOf(web);
        assertEquals(HOME + "index.html", shadow.getLastLoadedUrl());
        assertTrue(web.getSettings().getJavaScriptEnabled());
        assertTrue(web.getSettings().getBlockNetworkLoads());
        assertFalse(web.getSettings().getAllowFileAccess());
        assertFalse(web.getSettings().getAllowContentAccess());
        Object bridge = shadow.getJavascriptInterface("RevizDatabase");
        assertTrue(bridge instanceof StudyDatabase);
        assertTrue(bridge.getClass().getMethod("content").isAnnotationPresent(JavascriptInterface.class));
        assertTrue(bridge.getClass().getMethod("load").isAnnotationPresent(JavascriptInterface.class));
        assertTrue(bridge.getClass().getMethod("save", String.class).isAnnotationPresent(JavascriptInterface.class));
    }

    @Test public void onlyServesAllowedBundledResourcesThroughTheWebView() throws Exception {
        var client = web.getWebViewClient();
        var home = client.shouldInterceptRequest(web, request(HOME + "index.html", true));
        assertEquals("text/html", home.getMimeType());
        assertEquals("UTF-8", home.getEncoding());
        try (var html = home.getData()) {
            assertTrue(new String(html.readAllBytes(), StandardCharsets.UTF_8).contains("assets/app.js"));
        }
        var js = client.shouldInterceptRequest(web, request(HOME + "assets/app.js", false));
        assertEquals("text/javascript", js.getMimeType());
        js.getData().close();

        for (String url : new String[]{HOME + "study-content.json", HOME + "missing.js",
                HOME + "%2e%2e/index.html", "https://example.org/index.html",
                "http://appassets.androidplatform.net/assets/index.html"}) {
            var denied = client.shouldInterceptRequest(web, request(url, false));
            assertEquals(url, 404, denied.getStatusCode());
            denied.getData().close();
        }
    }

    @Test public void opensOnlyTopLevelHttpsLinksInTheSystemBrowser() {
        var client = web.getWebViewClient();
        assertFalse(client.shouldOverrideUrlLoading(web, request(HOME + "index.html#fiches", true)));
        assertTrue(client.shouldOverrideUrlLoading(web, request("https://example.org/script.js", false)));
        assertTrue(client.shouldOverrideUrlLoading(web, request("http://example.org", true)));
        assertNull(shadowOf(activity).getNextStartedActivity());

        var url = "https://istqb.org/certifications/";
        assertTrue(client.shouldOverrideUrlLoading(web, request(url, true)));
        Intent intent = shadowOf(activity).getNextStartedActivity();
        assertEquals(Intent.ACTION_VIEW, intent.getAction());
        assertEquals(Uri.parse(url), intent.getData());
    }

    private static WebResourceRequest request(String url, boolean mainFrame) {
        return new WebResourceRequest() {
            @Override public Uri getUrl() { return Uri.parse(url); }
            @Override public boolean isForMainFrame() { return mainFrame; }
            @Override public boolean isRedirect() { return false; }
            @Override public boolean hasGesture() { return false; }
            @Override public String getMethod() { return "GET"; }
            @Override public Map<String, String> getRequestHeaders() { return Map.of(); }
        };
    }
}
