package com.htmltoapk.pro.data

import android.content.Context
import com.htmltoapk.pro.build.GithubConfig
import org.json.JSONArray
import org.json.JSONObject

data class BuildRecord(
    val id: String,
    val project: String,
    val appName: String,
    val status: String,
    val time: Long,
    val apkPath: String?,
    val size: Long
)

class AppPrefs(context: Context) {
    private val sp = context.getSharedPreferences("htmltoapk_prefs", Context.MODE_PRIVATE)

    var defaultPackage: String
        get() = sp.getString("pkg", "com.example.app") ?: "com.example.app"
        set(v) { sp.edit().putString("pkg", v).apply() }

    var defaultVersionName: String
        get() = sp.getString("vname", "1.0") ?: "1.0"
        set(v) { sp.edit().putString("vname", v).apply() }

    var defaultVersionCode: Int
        get() = sp.getInt("vcode", 1)
        set(v) { sp.edit().putInt("vcode", v).apply() }

    var serverUrl: String
        get() = (sp.getString("server", "") ?: "").trimEnd('/')
        set(v) { sp.edit().putString("server", v.trimEnd('/')).apply() }

    var ghOwner: String
        get() = sp.getString("gh_owner", "") ?: ""
        set(v) { sp.edit().putString("gh_owner", v.trim()).apply() }

    var ghRepo: String
        get() = sp.getString("gh_repo", "") ?: ""
        set(v) { sp.edit().putString("gh_repo", v.trim()).apply() }

    var ghToken: String
        get() = sp.getString("gh_token", "") ?: ""
        set(v) { sp.edit().putString("gh_token", v.trim()).apply() }

    fun githubConfig(): GithubConfig? =
        if (ghOwner.isBlank() || ghRepo.isBlank() || ghToken.isBlank()) null
        else GithubConfig(ghOwner, ghRepo, ghToken)

    fun builds(): List<BuildRecord> {
        val arr = JSONArray(sp.getString("builds", "[]") ?: "[]")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            BuildRecord(
                o.getString("id"), o.getString("project"), o.getString("appName"), o.getString("status"),
                o.getLong("time"), o.optString("apk").ifBlank { null }, o.optLong("size")
            )
        }.reversed()
    }

    fun addBuild(r: BuildRecord) {
        val arr = JSONArray(sp.getString("builds", "[]") ?: "[]")
        arr.put(
            JSONObject()
                .put("id", r.id)
                .put("project", r.project)
                .put("appName", r.appName)
                .put("status", r.status)
                .put("time", r.time)
                .put("apk", r.apkPath ?: "")
                .put("size", r.size)
        )
        sp.edit().putString("builds", arr.toString()).apply()
    }

    fun clearBuilds() {
        sp.edit().remove("builds").apply()
    }
}
