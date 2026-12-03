package com.htmltoapk.pro.editor

import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.htmltoapk.pro.R
import com.htmltoapk.pro.data.HtmlBundler
import com.htmltoapk.pro.data.Project
import com.htmltoapk.pro.data.ProjectStore
import com.htmltoapk.pro.ui.dp
import com.htmltoapk.pro.ui.show
import com.htmltoapk.pro.ui.toast
import java.io.File

class PreviewActivity : AppCompatActivity() {

    private lateinit var project: Project
    private lateinit var web: WebView
    private lateinit var console: TextView
    private lateinit var consoleBox: View
    private lateinit var toolbar: View
    private lateinit var exitFull: Button
    private var mobile = true
    private var consoleVisible = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_preview)

        val found = ProjectStore(this).get(intent.getStringExtra("id").orEmpty())
        if (found == null) {
            toast("Project tidak ditemukan")
            finish()
            return
        }
        project = found

        toolbar = findViewById(R.id.previewToolbar)
        consoleBox = findViewById(R.id.consoleBox)
        console = findViewById(R.id.console)
        exitFull = findViewById(R.id.btnExitFull)
        web = findViewById(R.id.web)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowFileAccessFromFileURLs = true
            allowUniversalAccessFromFileURLs = true
            cacheMode = WebSettings.LOAD_NO_CACHE
        }
        web.webViewClient = WebViewClient()
        web.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                val src = m.sourceId()?.substringAfterLast('/') ?: ""
                console.append("[${m.messageLevel()}] ${m.message()}  ($src:${m.lineNumber()})\n")
                return true
            }
        }

        findViewById<Button>(R.id.btnRefresh).setOnClickListener { reload() }
        findViewById<Button>(R.id.btnView).setOnClickListener {
            mobile = !mobile
            (it as Button).text = if (mobile) "Mobile" else "Desktop"
            applyViewport()
        }
        findViewById<Button>(R.id.btnConsole).setOnClickListener {
            consoleVisible = !consoleVisible
            consoleBox.show(consoleVisible)
        }
        findViewById<Button>(R.id.btnClearConsole).setOnClickListener { console.text = "" }
        findViewById<Button>(R.id.btnFull).setOnClickListener { setFullscreen(true) }
        exitFull.setOnClickListener { setFullscreen(false) }

        consoleBox.show(false)
        applyViewport()
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        File(project.dir, "_preview.html").writeText(HtmlBundler.bundle(project.dir))
        web.loadUrl(Uri.fromFile(File(project.dir, "_preview.html")).toString())
    }

    private fun applyViewport() {
        val lp = web.layoutParams as FrameLayout.LayoutParams
        lp.width = if (mobile) dp(390) else ViewGroup.LayoutParams.MATCH_PARENT
        lp.gravity = Gravity.CENTER_HORIZONTAL
        web.layoutParams = lp
    }

    private fun setFullscreen(on: Boolean) {
        toolbar.show(!on)
        if (on) consoleBox.show(false) else consoleBox.show(consoleVisible)
        exitFull.show(on)
    }
}
