package com.htmltoapk.pro.ui

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.htmltoapk.pro.R
import com.htmltoapk.pro.build.ApkBuilder
import com.htmltoapk.pro.build.BuildConfig
import com.htmltoapk.pro.build.BuildResult
import com.htmltoapk.pro.data.AppPrefs
import com.htmltoapk.pro.data.BuildRecord
import com.htmltoapk.pro.data.Project
import com.htmltoapk.pro.data.ProjectStore
import java.io.File

class BuilderFragment : Fragment(R.layout.fragment_builder) {

    private lateinit var store: ProjectStore
    private lateinit var prefs: AppPrefs
    private var projects: List<Project> = emptyList()
    private var lastApk: File? = null
    private var lastSource: File? = null
    private var busy = false

    override fun onViewCreated(v: View, savedInstanceState: Bundle?) {
        store = ProjectStore(requireContext())
        prefs = AppPrefs(requireContext())

        v.findViewById<Spinner>(R.id.spinnerOrientation).adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_dropdown_item,
            listOf("portrait", "landscape", "unspecified")
        )
        v.findViewById<Spinner>(R.id.spinnerPreset).adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_dropdown_item,
            listOf("Lightweight", "Standard", "Performance")
        )
        v.findViewById<Button>(R.id.btnApplyPreset).apply {
            glassPress()
            setOnClickListener { applyPreset(v, v.findViewById<Spinner>(R.id.spinnerPreset).selectedItemPosition) }
        }

        v.findViewById<EditText>(R.id.inputPackage).setText(prefs.defaultPackage)
        v.findViewById<EditText>(R.id.inputVersionName).setText(prefs.defaultVersionName)
        v.findViewById<EditText>(R.id.inputVersionCode).setText(prefs.defaultVersionCode.toString())
        v.findViewById<EditText>(R.id.inputServer).setText(prefs.serverUrl)
        v.findViewById<EditText>(R.id.inputStatusColor).setText("#000000")
        v.findViewById<EditText>(R.id.inputNavColor).setText("#000000")
        v.findViewById<EditText>(R.id.inputSplashColor).setText("#000000")
        v.findViewById<CheckBox>(R.id.cbInternet).isChecked = true
        v.findViewById<CheckBox>(R.id.cbFullscreen).isChecked = false
        applyPreset(v, 1)

        v.findViewById<Button>(R.id.btnBuild).apply {
            glassPress()
            setOnClickListener { startBuild(v) }
        }
        v.findViewById<Button>(R.id.btnDownloadApk).apply {
            glassPress()
            setOnClickListener { lastApk?.let { requireContext().shareFile(it, "application/vnd.android.package-archive") } }
        }
        v.findViewById<Button>(R.id.btnShareSource).apply {
            glassPress()
            setOnClickListener { lastSource?.let { requireContext().shareFile(it, "application/zip") } }
        }
    }

    override fun onResume() {
        super.onResume()
        projects = store.list()
        view?.findViewById<Spinner>(R.id.spinnerProject)?.adapter = ArrayAdapter(
            requireContext(), android.R.layout.simple_spinner_dropdown_item, projects.map { it.name }
        )
    }

    private fun applyPreset(v: View, position: Int) {
        val (splash, offline) = when (position) {
            0 -> "0" to false
            2 -> "600" to true
            else -> "1200" to true
        }
        v.findViewById<EditText>(R.id.inputSplashMs).setText(splash)
        v.findViewById<CheckBox>(R.id.cbOffline).isChecked = offline
    }

    private fun View.text(id: Int): String = findViewById<EditText>(id).text.toString().trim()
    private fun View.flag(id: Int): Boolean = findViewById<CheckBox>(id).isChecked

    private fun startBuild(v: View) {
        if (busy) return
        val project = projects.getOrNull(v.findViewById<Spinner>(R.id.spinnerProject).selectedItemPosition)
        if (project == null) {
            requireContext().toast("Buat atau import project terlebih dahulu")
            return
        }
        val cfg = BuildConfig(
            appName = v.text(R.id.inputAppName),
            packageName = v.text(R.id.inputPackage),
            versionName = v.text(R.id.inputVersionName),
            versionCode = v.text(R.id.inputVersionCode).toIntOrNull() ?: 0,
            orientation = v.findViewById<Spinner>(R.id.spinnerOrientation).selectedItem.toString(),
            statusBarColor = v.text(R.id.inputStatusColor),
            navBarColor = v.text(R.id.inputNavColor),
            splashColor = v.text(R.id.inputSplashColor),
            splashMs = v.text(R.id.inputSplashMs).toIntOrNull() ?: -1,
            internet = v.flag(R.id.cbInternet),
            fullscreen = v.flag(R.id.cbFullscreen),
            offline = v.flag(R.id.cbOffline)
        )
        val server = v.text(R.id.inputServer).trimEnd('/')
        prefs.serverUrl = server

        busy = true
        lastApk = null
        lastSource = null
        v.findViewById<ProgressBar>(R.id.buildProgress).progress = 0
        v.findViewById<TextView>(R.id.buildLog).text = ""
        v.findViewById<TextView>(R.id.buildStatus).text = "Memulai build..."
        v.findViewById<Button>(R.id.btnDownloadApk).visibility = View.GONE
        v.findViewById<Button>(R.id.btnShareSource).visibility = View.GONE

        val app = requireContext().applicationContext
        Thread {
            val result = try {
                ApkBuilder(app).build(
                    project, cfg, server,
                    onProgress = { pct, msg -> ui { updateProgress(v, pct, msg) } },
                    onLog = { line -> ui { appendLog(v, line) } }
                )
            } catch (e: Exception) {
                BuildResult(false, "Build gagal: ${e.message}", null, null, "-")
            }
            ui { finishBuild(v, result, cfg, project) }
        }.start()
    }

    private fun ui(block: () -> Unit) {
        activity?.runOnUiThread { block() }
    }

    private fun updateProgress(v: View, pct: Int, msg: String) {
        v.findViewById<ProgressBar>(R.id.buildProgress).progress = pct
        v.findViewById<TextView>(R.id.buildStatus).text = msg
    }

    private fun appendLog(v: View, line: String) {
        v.findViewById<TextView>(R.id.buildLog).append(line + "\n")
    }

    private fun finishBuild(v: View, r: BuildResult, cfg: BuildConfig, project: Project) {
        busy = false
        lastApk = r.apk
        lastSource = r.source
        v.findViewById<TextView>(R.id.buildStatus).text = (if (r.ok) "✔ " else "✖ ") + r.message
        if (r.ok) v.findViewById<ProgressBar>(R.id.buildProgress).progress = 100
        val status = when {
            r.apk != null -> "success"
            r.ok -> "source"
            else -> "failed"
        }
        prefs.addBuild(
            BuildRecord(
                id = r.buildId,
                project = project.name,
                appName = cfg.appName,
                status = status,
                time = System.currentTimeMillis(),
                apkPath = r.apk?.absolutePath,
                size = r.apk?.length() ?: 0L
            )
        )
        v.findViewById<Button>(R.id.btnDownloadApk).visibility = if (r.apk != null) View.VISIBLE else View.GONE
        v.findViewById<Button>(R.id.btnShareSource).visibility = if (r.source != null) View.VISIBLE else View.GONE
    }
}
