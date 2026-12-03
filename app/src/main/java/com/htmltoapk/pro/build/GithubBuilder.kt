package com.htmltoapk.pro.build

import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.util.zip.ZipInputStream

data class GithubConfig(val owner: String, val repo: String, val token: String)

/**
 * Mengunggah source ZIP ke folder incoming/ repository GitHub, lalu menunggu
 * workflow "Konversi Source ZIP ke APK" selesai dan mengunduh APK-nya.
 */
class GithubBuilder(private val cfg: GithubConfig) {

    companion object {
        const val WORKFLOW_NAME = "Konversi Source ZIP ke APK"
        const val ARTIFACT_NAME = "APK-hasil-konversi"
    }

    private val base = "https://api.github.com/repos/${cfg.owner}/${cfg.repo}"

    /** Mengembalikan waktu (ms) saat file diunggah, dipakai untuk mencari run yang benar. */
    fun uploadSource(zip: File, fileName: String): Long {
        val body = JSONObject()
            .put("message", "build $fileName")
            .put("content", Base64.encodeToString(zip.readBytes(), Base64.NO_WRAP))
        call("$base/contents/incoming/$fileName", "PUT", body.toString().toByteArray())
        return System.currentTimeMillis()
    }

    fun waitForApk(
        since: Long,
        outDir: File,
        outName: String,
        onProgress: (Int, String) -> Unit,
        onLog: (String) -> Unit
    ): File {
        val deadline = System.currentTimeMillis() + 30 * 60_000L
        val cutoff = since - 2 * 60_000L
        var runId: Long? = null
        var lastStatus = ""
        onProgress(70, "Menunggu GitHub Actions mulai")

        while (System.currentTimeMillis() < deadline) {
            if (runId == null) {
                val runs = JSONObject(call("$base/actions/runs?per_page=15")).getJSONArray("workflow_runs")
                for (i in 0 until runs.length()) {
                    val r = runs.getJSONObject(i)
                    val created = Instant.parse(r.getString("created_at")).toEpochMilli()
                    if (r.getString("name") == WORKFLOW_NAME && created >= cutoff) {
                        runId = r.getLong("id")
                        onLog("Run GitHub Actions #${r.getLong("run_number")} dimulai")
                        break
                    }
                }
            }
            val id = runId
            if (id != null) {
                val run = JSONObject(call("$base/actions/runs/$id"))
                val status = run.getString("status")
                if (status != lastStatus) {
                    lastStatus = status
                    onLog("Status GitHub: $status")
                }
                onProgress(75, "GitHub Actions: $status")
                if (status == "completed") {
                    val conclusion = run.optString("conclusion")
                    if (conclusion != "success") {
                        throw IOException("build di GitHub $conclusion. Buka tab Actions di GitHub untuk melihat log")
                    }
                    return downloadApk(id, outDir, outName, onLog)
                }
            }
            Thread.sleep(8000)
        }
        throw IOException("timeout menunggu GitHub Actions (30 menit)")
    }

    private fun downloadApk(runId: Long, outDir: File, outName: String, onLog: (String) -> Unit): File {
        val artifacts = JSONObject(call("$base/actions/runs/$runId/artifacts")).getJSONArray("artifacts")
        var url: String? = null
        for (i in 0 until artifacts.length()) {
            val a = artifacts.getJSONObject(i)
            if (a.getString("name") == ARTIFACT_NAME) url = a.getString("archive_download_url")
        }
        val downloadUrl = url ?: throw IOException("artifact $ARTIFACT_NAME tidak ditemukan")
        val zipBytes = http(downloadUrl)
        onLog("Artifact diunduh, mengekstrak APK")

        val out = File(outDir, outName)
        ZipInputStream(zipBytes.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.endsWith(".apk")) {
                    out.outputStream().use { zis.copyTo(it) }
                    return out
                }
                entry = zis.nextEntry
            }
        }
        throw IOException("file .apk tidak ada di dalam artifact")
    }

    private fun call(url: String, method: String = "GET", body: ByteArray? = null): String =
        String(http(url, method, body))

    private fun http(url: String, method: String = "GET", body: ByteArray? = null): ByteArray {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 60_000
            setRequestProperty("Authorization", "Bearer ${cfg.token}")
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
        }
        if (body != null) conn.outputStream.use { it.write(body) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val bytes = stream?.readBytes() ?: ByteArray(0)
        if (code !in 200..299) throw IOException("GitHub HTTP $code: ${String(bytes)}")
        return bytes
    }
}
