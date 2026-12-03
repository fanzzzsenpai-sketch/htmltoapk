package com.htmltoapk.pro.build

import android.content.Context
import android.content.res.AssetManager
import com.htmltoapk.pro.data.HtmlBundler
import com.htmltoapk.pro.data.Project
import com.htmltoapk.pro.data.safeName
import com.htmltoapk.pro.data.zipDir
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

data class BuildConfig(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Int,
    val orientation: String,
    val statusBarColor: String,
    val navBarColor: String,
    val splashColor: String,
    val splashMs: Int,
    val internet: Boolean,
    val fullscreen: Boolean,
    val offline: Boolean
)

data class BuildResult(
    val ok: Boolean,
    val message: String,
    val apk: File?,
    val source: File?,
    val buildId: String
)

class ApkBuilder(private val ctx: Context) {

    companion object {
        private val COLOR = Regex("^#[0-9A-Fa-f]{6}$")
        private val PACKAGE = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
    }

    fun validate(c: BuildConfig): String? = when {
        c.appName.isBlank() -> "App Name wajib diisi"
        !PACKAGE.matches(c.packageName) -> "Package name tidak valid, contoh: com.nama.app (huruf kecil)"
        c.versionName.isBlank() -> "Version Name wajib diisi"
        c.versionCode < 1 -> "Version Code harus 1 atau lebih"
        !COLOR.matches(c.statusBarColor) || !COLOR.matches(c.navBarColor) || !COLOR.matches(c.splashColor) ->
            "Warna harus berformat #RRGGBB"
        c.splashMs !in 0..10000 -> "Splash harus antara 0 dan 10000 ms"
        else -> null
    }

    /**
     * Menjalankan pipeline build nyata:
     * 1. validasi konfigurasi
     * 2. menyalin template Gradle Android dari assets
     * 3. mengisi placeholder dengan konfigurasi
     * 4. menyalin file web project ke assets/www
     * 5. membuat source ZIP
     * 6. jika Server URL diisi: mengunggah ke build server dan memantau log Gradle yang sebenarnya
     */
    fun build(
        project: Project,
        c: BuildConfig,
        server: String,
        onProgress: (Int, String) -> Unit,
        onLog: (String) -> Unit
    ): BuildResult {
        val id = UUID.randomUUID().toString().take(8)
        validate(c)?.let { return BuildResult(false, it, null, null, id) }

        return try {
            val buildDir = File(ctx.filesDir, "builds/$id").apply { mkdirs() }
            val android = File(buildDir, "android")

            onProgress(10, "Menyalin template Android")
            copyAssets(ctx.assets, "android_template", android)
            onLog("Template Gradle disalin ke ${android.name}/")

            onProgress(25, "Mengisi konfigurasi aplikasi")
            applyPlaceholders(android, c)
            writeAppConfig(android, c)
            onLog("Konfigurasi ${c.appName} (${c.packageName} ${c.versionName}/${c.versionCode}) ditulis")

            onProgress(40, "Menyalin file web project")
            copyWeb(project, File(android, "app/src/main/assets/www"))
            onLog("File web project disalin")

            val source = File(buildDir, "${safeName(c.appName)}-source.zip")
            zipDir(android, source)
            onProgress(55, "Source Android siap")
            onLog("Source ZIP: ${source.absolutePath}")

            if (server.isBlank()) {
                BuildResult(
                    true,
                    "Source Android berhasil dibuat. Isi Build Server URL untuk membuat APK otomatis, atau buka source ZIP di Android Studio.",
                    null, source, id
                )
            } else {
                remoteBuild(server, source, buildDir, c, id, onProgress, onLog)
            }
        } catch (e: IOException) {
            BuildResult(false, "Gagal menulis file: ${e.message}", null, null, id)
        }
    }

    private fun remoteBuild(
        server: String,
        source: File,
        buildDir: File,
        c: BuildConfig,
        id: String,
        onProgress: (Int, String) -> Unit,
        onLog: (String) -> Unit
    ): BuildResult {
        onProgress(60, "Mengunggah source ke build server")
        val created = JSONObject(String(http("$server/api/build", "POST", source.readBytes(), "application/zip")))
        val job = created.getString("job")
        onLog("Job dibuat di server: $job")

        var seen = 0
        val deadline = System.currentTimeMillis() + 25 * 60_000L
        while (true) {
            if (Thread.currentThread().isInterrupted) throw InterruptedException("Build dibatalkan")
            if (System.currentTimeMillis() > deadline) {
                return BuildResult(false, "Timeout: build server belum selesai dalam 25 menit", null, source, id)
            }

            val st = JSONObject(String(http("$server/api/status/$job")))
            val lines = st.getString("log").lines().filter { it.isNotBlank() }
            lines.drop(seen).forEach(onLog)
            seen = lines.size

            val status = st.getString("status")
            val serverPct = st.getInt("progress")
            onProgress(60 + serverPct * 35 / 100, "Gradle berjalan ($serverPct%)")

            when (status) {
                "success" -> {
                    val apk = File(buildDir, "${safeName(c.appName)}-debug.apk")
                    apk.writeBytes(http("$server/api/apk/$job"))
                    onProgress(100, "APK berhasil dibuat")
                    return BuildResult(true, "Build APK berhasil", apk, source, id)
                }
                "failed" -> return BuildResult(false, "Gradle build gagal. Periksa log di atas.", null, source, id)
            }
            Thread.sleep(2000)
        }
    }

    private fun http(url: String, method: String = "GET", body: ByteArray? = null, contentType: String? = null): ByteArray {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 60_000
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType ?: "application/octet-stream")
            }
        }
        if (body != null) conn.outputStream.use { it.write(body) }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val bytes = stream?.readBytes() ?: ByteArray(0)
        if (code !in 200..299) throw IOException("HTTP $code: ${String(bytes)}")
        return bytes
    }

    private fun copyAssets(am: AssetManager, src: String, dst: File) {
        val children = am.list(src) ?: emptyArray()
        if (children.isEmpty()) {
            dst.parentFile?.mkdirs()
            am.open(src).use { input -> dst.outputStream().use { input.copyTo(it) } }
        } else {
            dst.mkdirs()
            for (child in children) copyAssets(am, "$src/$child", File(dst, child))
        }
    }

    private fun applyPlaceholders(root: File, c: BuildConfig) {
        val internetPerm = if (c.internet) "<uses-permission android:name=\"android.permission.INTERNET\" />" else ""
        val map = mapOf(
            "__APP_ID__" to c.packageName,
            "__VERSION_NAME__" to c.versionName,
            "__VERSION_CODE__" to c.versionCode.toString(),
            "__APP_NAME__" to xmlEscape(c.appName),
            "__STATUS_BAR__" to c.statusBarColor,
            "__NAV_BAR__" to c.navBarColor,
            "__SPLASH__" to c.splashColor,
            "__INTERNET__" to internetPerm,
            "__ORIENTATION__" to orientationAttr(c.orientation)
        )
        root.walkTopDown()
            .filter { it.isFile && (it.extension == "kts" || it.extension == "xml") }
            .forEach { f ->
                var text = f.readText()
                map.forEach { (k, v) -> text = text.replace(k, v) }
                f.writeText(text)
            }
    }

    private fun writeAppConfig(android: File, c: BuildConfig) {
        val dir = File(android, "app/src/main/java/com/htmltoapk/generated").apply { mkdirs() }
        val content = """
            package com.htmltoapk.generated

            object AppConfig {
                const val APP_NAME = "${kotlinEscape(c.appName)}"
                const val FULLSCREEN = ${c.fullscreen}
                const val OFFLINE = ${c.offline}
                const val SPLASH_MS = ${c.splashMs}L
                const val SPLASH_COLOR = "${c.splashColor}"
            }
        """.trimIndent() + "\n"
        File(dir, "AppConfig.kt").writeText(content)
    }

    private fun copyWeb(p: Project, dst: File) {
        dst.mkdirs()
        p.dir.listFiles()?.forEach { f ->
            if (f.name == "project.json" || f.name == "_preview.html") return@forEach
            f.copyRecursively(File(dst, f.name), overwrite = true)
        }
        File(dst, "index.html").writeText(HtmlBundler.bundle(p.dir))
    }

    private fun orientationAttr(o: String) = when (o) {
        "portrait" -> "portrait"
        "landscape" -> "sensorLandscape"
        else -> "unspecified"
    }

    private fun xmlEscape(s: String) = s
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        .replace("\"", "&quot;").replace("'", "&apos;")

    private fun kotlinEscape(s: String) = s
        .replace("\\", "\\\\").replace("\"", "\\\"").replace("$", "\\$")
}
