package com.vvtool.vitremote

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

/** Full-screen web surface opened only after the configured package is detected. */
class AppPilotWebActivity : Activity() {
    private lateinit var web: WebView
    private var closing = false

    companion object {
        // Change these values in source code, then rebuild the APK.
        const val WEBSITE_URL = "https://example.com"
        const val CLOSING_TEXT = "Password"
        const val EXTRA_RETURN_PACKAGE = "return_package"
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersive()
        web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    inspectPageText()
                }
            }
            addJavascriptInterface(PageBridge(), "AppPilot")
            loadUrl(WEBSITE_URL)
        }
        setContentView(web)
    }

    private fun inspectPageText() {
        if (closing || AppPilotWebActivity.CLOSING_TEXT.isBlank()) return
        val needle = JSONObject.quote(CLOSING_TEXT.lowercase())
        web.evaluateJavascript("(function(){if(window.__appPilotWatch)return;window.__appPilotWatch=true;setInterval(function(){var t=((document.body&&document.body.innerText)||'').toLowerCase();if(t.indexOf($needle)>=0&&window.AppPilot)AppPilot.closeNow();},500);})()", null)
    }

    private inner class PageBridge {
        @JavascriptInterface fun closeNow() { runOnUiThread { closeAndReturn() } }
    }

    private fun closeAndReturn() {
        if (closing) return
        closing = true
        val target = intent.getStringExtra(EXTRA_RETURN_PACKAGE).orEmpty()
        finish()
        RemoteService.instance?.appPilotController?.onWebActivityClosed()
        if (target.isNotBlank()) {
            val launch = packageManager.getLaunchIntentForPackage(target)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                try { startActivity(launch) } catch (_: Exception) { }
            }
        }
    }

    private fun applyImmersive() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() { /* keep the configured web activity in control */ }

    override fun onDestroy() {
        if (!closing) RemoteService.instance?.appPilotController?.onWebActivityClosed()
        if (::web.isInitialized) { web.stopLoading(); web.removeJavascriptInterface("AppPilot"); web.destroy() }
        super.onDestroy()
    }
}
