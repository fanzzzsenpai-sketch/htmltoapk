package com.htmltoapk.pro.ui

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.htmltoapk.pro.R
import com.htmltoapk.pro.data.AppPrefs
import com.htmltoapk.pro.data.ProjectStore
import java.io.File

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    override fun onViewCreated(v: View, savedInstanceState: Bundle?) {
        val prefs = AppPrefs(requireContext())
        v.findViewById<EditText>(R.id.inputDefaultPkg).setText(prefs.defaultPackage)
        v.findViewById<EditText>(R.id.inputDefaultVersion).setText(prefs.defaultVersionName)
        v.findViewById<EditText>(R.id.inputDefaultVCode).setText(prefs.defaultVersionCode.toString())
        v.findViewById<EditText>(R.id.inputServerDefault).setText(prefs.serverUrl)
        v.findViewById<EditText>(R.id.inputGhOwner).setText(prefs.ghOwner)
        v.findViewById<EditText>(R.id.inputGhRepo).setText(prefs.ghRepo)
        v.findViewById<EditText>(R.id.inputGhToken).setText(prefs.ghToken)

        v.findViewById<Button>(R.id.btnSaveSettings).apply {
            glassPress()
            setOnClickListener {
                prefs.defaultPackage = v.findViewById<EditText>(R.id.inputDefaultPkg).text.toString().trim()
                prefs.defaultVersionName = v.findViewById<EditText>(R.id.inputDefaultVersion).text.toString().trim()
                prefs.defaultVersionCode = v.findViewById<EditText>(R.id.inputDefaultVCode).text.toString().toIntOrNull() ?: 1
                prefs.serverUrl = v.findViewById<EditText>(R.id.inputServerDefault).text.toString().trim()
                prefs.ghOwner = v.findViewById<EditText>(R.id.inputGhOwner).text.toString()
                prefs.ghRepo = v.findViewById<EditText>(R.id.inputGhRepo).text.toString()
                prefs.ghToken = v.findViewById<EditText>(R.id.inputGhToken).text.toString()
                requireContext().toast("Pengaturan disimpan")
            }
        }

        v.findViewById<Button>(R.id.btnClearBuilds).apply {
            glassPress()
            setOnClickListener {
                File(requireContext().filesDir, "builds").deleteRecursively()
                prefs.clearBuilds()
                refreshStorage(v)
                requireContext().toast("Cache build dihapus")
            }
        }

        v.findViewById<TextView>(R.id.aboutText).text =
            "HTML TO APK PRO 1.0.0\n" +
            "Mode GitHub: isi Owner, Repo, dan Token. Build APK akan membangun APK lewat GitHub Actions dan mengunduhnya otomatis.\n" +
            "Mode server: isi Build Server URL (server/build_server.py).\n" +
            "Tanpa keduanya: hanya menghasilkan source ZIP."

        refreshStorage(v)
    }

    private fun refreshStorage(v: View) {
        val ctx = requireContext()
        val projectBytes = ProjectStore(ctx).list().sumOf { it.sizeBytes() }
        val buildBytes = File(ctx.filesDir, "builds").walkTopDown().filter { it.isFile }.sumOf { it.length() }
        v.findViewById<TextView>(R.id.storageText).text = "Project: ${kb(projectBytes)}\nBuild: ${kb(buildBytes)}"
    }
}
