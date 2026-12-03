package com.htmltoapk.pro.ui

import android.app.AlertDialog
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.htmltoapk.pro.R
import com.htmltoapk.pro.data.AppPrefs
import com.htmltoapk.pro.data.CodeFormatter
import com.htmltoapk.pro.data.Project
import com.htmltoapk.pro.data.ProjectStore
import com.htmltoapk.pro.data.Templates
import java.io.File

class ToolsFragment : Fragment(R.layout.fragment_tools) {

    private lateinit var store: ProjectStore
    private lateinit var prefs: AppPrefs
    private var projects: List<Project> = emptyList()

    override fun onViewCreated(v: View, savedInstanceState: Bundle?) {
        store = ProjectStore(requireContext())
        prefs = AppPrefs(requireContext())

        v.findViewById<Button>(R.id.btnFormatAll).apply {
            glassPress()
            setOnClickListener {
                selected(v)?.let { p ->
                    listOf(p.indexFile to "html", p.cssFile to "css", p.jsFile to "js").forEach { (f, type) ->
                        if (f.exists()) f.writeText(CodeFormatter.format(f.readText(), type))
                    }
                    store.touch(p)
                    out(v, "Format selesai untuk ${p.name}")
                }
            }
        }

        v.findViewById<Button>(R.id.btnAnalyze).apply {
            glassPress()
            setOnClickListener {
                selected(v)?.let { p ->
                    val builds = prefs.builds().filter { it.project == p.name }
                    out(v, buildString {
                        appendLine("Ukuran project: ${kb(p.sizeBytes())}")
                        appendLine("Riwayat build:")
                        if (builds.isEmpty()) appendLine("• Belum ada build")
                        builds.take(10).forEach {
                            appendLine("• ${it.appName} — ${it.status} — APK ${kb(it.size)} — ${fmtDate(it.time)}")
                        }
                    })
                }
            }
        }

        v.findViewById<Button>(R.id.btnTemplates).apply {
            glassPress()
            setOnClickListener {
                AlertDialog.Builder(requireContext())
                    .setTitle("Pilih template")
                    .setItems(Templates.names.toTypedArray()) { _, which ->
                        val p = store.createFromTemplate(Templates.names[which], Templates.names[which])
                        requireContext().openEditor(p.id)
                    }
                    .show()
            }
        }

        v.findViewById<Button>(R.id.btnAssets).apply {
            glassPress()
            setOnClickListener {
                selected(v)?.let { p ->
                    val dir = File(p.dir, "assets").apply { mkdirs() }
                    val files = dir.listFiles()?.filter { it.isFile }.orEmpty()
                    out(
                        v,
                        if (files.isEmpty()) {
                            "Folder assets kosong: ${dir.absolutePath}\nIsi folder ini lewat Export ZIP, edit di luar aplikasi, lalu Import ZIP. Referensi dari kode: assets/nama-file."
                        } else {
                            files.joinToString("\n") { "• assets/${it.name} (${kb(it.length())})" }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        projects = store.list()
        view?.findViewById<Spinner>(R.id.spinnerToolsProject)?.adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_dropdown_item, projects.map { it.name }
        )
    }

    private fun selected(v: View): Project? =
        projects.getOrNull(v.findViewById<Spinner>(R.id.spinnerToolsProject).selectedItemPosition)

    private fun out(v: View, text: String) {
        v.findViewById<TextView>(R.id.toolsOutput).text = text
    }
}
