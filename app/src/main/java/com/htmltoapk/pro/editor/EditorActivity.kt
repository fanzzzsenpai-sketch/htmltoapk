package com.htmltoapk.pro.editor

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.htmltoapk.pro.R
import com.htmltoapk.pro.data.CodeFormatter
import com.htmltoapk.pro.data.Project
import com.htmltoapk.pro.data.ProjectStore
import com.htmltoapk.pro.ui.glassPress
import com.htmltoapk.pro.ui.openPreview
import com.htmltoapk.pro.ui.toast

class EditorActivity : AppCompatActivity() {

    private lateinit var store: ProjectStore
    private lateinit var project: Project
    private lateinit var editor: EditText
    private var current = "html"
    private var loading = false
    private val handler = Handler(Looper.getMainLooper())
    private val autoSave = Runnable { save(true) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_editor)
        store = ProjectStore(this)

        val found = store.get(intent.getStringExtra("id").orEmpty())
        if (found == null) {
            toast("Project tidak ditemukan")
            finish()
            return
        }
        project = found
        editor = findViewById(R.id.editor)
        findViewById<TextView>(R.id.editorTitle).text = project.name

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnSave).apply {
            glassPress()
            setOnClickListener { save(false) }
        }
        findViewById<Button>(R.id.btnFormat).apply {
            glassPress()
            setOnClickListener { format() }
        }
        findViewById<Button>(R.id.btnPreview).apply {
            glassPress()
            setOnClickListener {
                save(true)
                openPreview(project.id)
            }
        }
        findViewById<Button>(R.id.tabHtml).setOnClickListener { switchTo("html") }
        findViewById<Button>(R.id.tabCss).setOnClickListener { switchTo("css") }
        findViewById<Button>(R.id.tabJs).setOnClickListener { switchTo("js") }

        editor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (loading) return
                handler.removeCallbacks(autoSave)
                handler.postDelayed(autoSave, 800)
            }
        })
        switchTo("html")
    }

    private fun fileFor(type: String) = when (type) {
        "css" -> project.cssFile
        "js" -> project.jsFile
        else -> project.indexFile
    }

    private fun switchTo(type: String) {
        save(true)
        current = type
        loading = true
        editor.setText(fileFor(type).takeIf { it.exists() }?.readText().orEmpty())
        loading = false
        findViewById<Button>(R.id.tabHtml).alpha = if (type == "html") 1f else 0.5f
        findViewById<Button>(R.id.tabCss).alpha = if (type == "css") 1f else 0.5f
        findViewById<Button>(R.id.tabJs).alpha = if (type == "js") 1f else 0.5f
    }

    private fun save(silent: Boolean) {
        if (!::project.isInitialized || !::editor.isInitialized) return
        handler.removeCallbacks(autoSave)
        fileFor(current).writeText(editor.text.toString())
        store.touch(project)
        if (!silent) toast("Tersimpan")
    }

    private fun format() {
        editor.setText(CodeFormatter.format(editor.text.toString(), current))
        toast("Kode diformat")
    }

    override fun onPause() {
        super.onPause()
        save(true)
    }
}
