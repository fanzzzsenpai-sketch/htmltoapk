package com.htmltoapk.pro.ui

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.htmltoapk.pro.MainActivity
import com.htmltoapk.pro.R
import com.htmltoapk.pro.data.AppPrefs
import com.htmltoapk.pro.data.ProjectStore
import java.io.File

class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var store: ProjectStore
    private lateinit var prefs: AppPrefs

    private val pickHtml = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { importUri(it, zip = false) }
    }
    private val pickZip = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { importUri(it, zip = true) }
    }

    override fun onViewCreated(v: View, savedInstanceState: Bundle?) {
        store = ProjectStore(requireContext())
        prefs = AppPrefs(requireContext())
        v.findViewById<Button>(R.id.btnNew).apply {
            glassPress()
            setOnClickListener {
                requireContext().askText("Nama project") { name ->
                    if (name.isNotBlank()) requireContext().openEditor(store.createFromTemplate(name, "Blank").id)
                }
            }
        }
        v.findViewById<Button>(R.id.btnImportHtml).apply {
            glassPress()
            setOnClickListener { pickHtml.launch(arrayOf("text/html", "text/plain")) }
        }
        v.findViewById<Button>(R.id.btnImportZip).apply {
            glassPress()
            setOnClickListener { pickZip.launch(arrayOf("application/zip", "application/x-zip-compressed")) }
        }
        v.findViewById<Button>(R.id.btnQuickBuild).apply {
            glassPress()
            setOnClickListener { (activity as? MainActivity)?.openTab(R.id.nav_builder) }
        }
        v.findViewById<Button>(R.id.btnQuickTools).apply {
            glassPress()
            setOnClickListener { (activity as? MainActivity)?.openTab(R.id.nav_tools) }
        }
    }

    override fun onResume() {
        super.onResume()
        val v = view ?: return
        val projects = store.list()
        val builds = prefs.builds()
        v.findViewById<TextView>(R.id.statProjects).text = "${projects.size}\nTotal Project"
        v.findViewById<TextView>(R.id.statApk).text = "${builds.count { it.apkPath != null }}\nAPK Berhasil"
        v.findViewById<TextView>(R.id.statusText).text =
            "Status: Siap • Build server: " + prefs.serverUrl.ifBlank { "belum diatur (mode source ZIP)" }
        v.findViewById<TextView>(R.id.recentText).text = projects.take(5)
            .joinToString("\n") { "• ${it.name} (${fmtDate(it.updatedAt)})" }
            .ifBlank { "Belum ada project" }
        v.findViewById<TextView>(R.id.historyText).text = builds.take(5)
            .joinToString("\n") { "• ${it.appName}: ${it.status} (${fmtDate(it.time)})" }
            .ifBlank { "Belum ada build" }
    }

    private fun importUri(uri: Uri, zip: Boolean) {
        val ctx = requireContext()
        try {
            val name = (uri.lastPathSegment ?: "Imported").substringAfterLast('/').substringBeforeLast('.')
            val project = if (zip) {
                val tmp = File(ctx.cacheDir, "import.zip")
                ctx.contentResolver.openInputStream(uri)!!.use { input ->
                    tmp.outputStream().use { input.copyTo(it) }
                }
                store.importZip(name, tmp)
            } else {
                val html = ctx.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                store.importHtml(name, html)
            }
            ctx.toast("Project diimpor: ${project.name}")
            ctx.openEditor(project.id)
        } catch (e: Exception) {
            ctx.toast("Import gagal: ${e.message}")
        }
    }
}
