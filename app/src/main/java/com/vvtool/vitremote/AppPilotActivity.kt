package com.vvtool.vitremote

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.TextView

class AppPilotActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
        val web = WebView(this)
        web.settings.javaScriptEnabled = false
        web.webViewClient = WebViewClient()
        setContentView(web)
        web.loadDataWithBaseURL(null, "<html><meta name='viewport' content='width=device-width,initial-scale=1'><body style='margin:0;background:#071526;color:white;font-family:sans-serif;display:grid;place-items:center;height:100vh;text-align:center'><div><div style='font-size:14px;letter-spacing:4px;color:#69b7ff'>VITREMOTE</div><h1>AppPilot</h1><p>Starting your authorized app session…</p><p style='color:#9fb4c9'>Selected package: ${AppPilotPrefs.target(this).replace("<", "&lt;").replace(">", "&gt;")}</p></div></body></html>", "text/html", "UTF-8", null)
    }
}
