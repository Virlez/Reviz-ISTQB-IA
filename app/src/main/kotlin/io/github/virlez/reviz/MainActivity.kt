package io.github.virlez.reviz

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import java.io.IOException
import kotlin.math.roundToInt

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private lateinit var database: StudyDatabase
    private var quizOpen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val frame = FrameLayout(this)
        frame.setBackgroundColor(BACKGROUND)
        if (Build.VERSION.SDK_INT >= 35) {
            frame.setOnApplyWindowInsetsListener { view, windowInsets ->
                val insets = windowInsets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime()
                )
                view.setPadding(insets.left, insets.top, insets.right, insets.bottom)
                WindowInsets.CONSUMED
            }
        }

        webView = WebView(this)
        webView.setBackgroundColor(BACKGROUND)
        webView.overScrollMode = View.OVER_SCROLL_NEVER
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.blockNetworkLoads = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        val fontScale = resources.configuration.fontScale
        settings.textZoom = if (fontScale <= 1f) 100 else (fontScale * 100).roundToInt()
        database = StudyDatabase(this)
        webView.addJavascriptInterface(database, "RevizDatabase")
        webView.addJavascriptInterface(QuizBridge(), "RevizQuiz")
        webView.webViewClient = LocalContentClient()

        frame.addView(webView, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ))
        setContentView(frame)
        if (savedInstanceState == null || webView.restoreState(savedInstanceState) == null) {
            webView.loadUrl(START_PAGE)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        webView.evaluateJavascript("typeof window.revizBack === 'function' && window.revizBack()") { handled ->
            if (handled != "true") super.onBackPressed()
        }
    }

    override fun onDestroy() {
        (webView.parent as? FrameLayout)?.removeView(webView)
        webView.removeJavascriptInterface("RevizQuiz")
        webView.removeJavascriptInterface("RevizDatabase")
        webView.destroy()
        database.close()
        super.onDestroy()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != QUIZ_REQUEST) return
        quizOpen = false
        val chapter = data?.getIntExtra(QuizActivity.CHAPTER, 0) ?: 0
        webView.evaluateJavascript("window.revizResumeAfterQuiz?.($chapter)", null)
    }

    private inner class QuizBridge {
        @JavascriptInterface
        fun open(chapter: Int, showSession: Boolean) = openQuiz(chapter, showSession, null)

        @JavascriptInterface
        fun retry(questionIds: String) = openQuiz(0, false, questionIds)
    }

    @Suppress("DEPRECATION")
    private fun openQuiz(chapter: Int, showSession: Boolean, questionIds: String?) = runOnUiThread {
        if (quizOpen || isFinishing || isDestroyed) return@runOnUiThread
        quizOpen = true
        startActivityForResult(Intent(this, QuizActivity::class.java).apply {
            putExtra(QuizActivity.CHAPTER, chapter)
            putExtra(QuizActivity.SHOW_SESSION, showSession)
            putExtra(QuizActivity.RETRY_IDS, questionIds)
        }, QUIZ_REQUEST)
    }

    private inner class LocalContentClient : WebViewClient() {
        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
            val uri = request.url
            val path = uri.path
            if (isLocal(uri) && path != null && path.startsWith(ASSET_PREFIX) && !path.contains("..")
                    && !path.endsWith(".json")) {
                val file = path.substring(ASSET_PREFIX.length)
                val mime = mimeType(file)
                val encoding = if (mime.startsWith("text/")) "UTF-8" else null
                try {
                    return WebResourceResponse(mime, encoding, assets.open(file))
                } catch (_: IOException) {
                    // Une ressource manquante reçoit la même réponse qu’une requête refusée.
                }
            }
            return WebResourceResponse(
                "text/plain", "UTF-8", 404, "Not Found", null,
                "Fichier indisponible".byteInputStream(Charsets.UTF_8)
            )
        }

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            if (isLocal(uri)) return false
            if (request.isForMainFrame && uri.scheme == "https") {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this@MainActivity, R.string.link_unavailable, Toast.LENGTH_SHORT).show()
                }
            }
            return true
        }
    }

    private companion object {
        const val QUIZ_REQUEST = 21
        const val ASSET_HOST = "appassets.androidplatform.net"
        const val ASSET_PREFIX = "/assets/"
        const val START_PAGE = "https://${ASSET_HOST}${ASSET_PREFIX}index.html"
        val BACKGROUND = Color.rgb(16, 17, 22)

        fun isLocal(uri: Uri): Boolean = uri.scheme == "https" && uri.host == ASSET_HOST

        fun mimeType(path: String): String = when {
            path.endsWith(".html") -> "text/html"
            path.endsWith(".css") -> "text/css"
            path.endsWith(".js") -> "text/javascript"
            path.endsWith(".webp") -> "image/webp"
            path.endsWith(".ttf") -> "font/ttf"
            else -> "application/octet-stream"
        }
    }
}
