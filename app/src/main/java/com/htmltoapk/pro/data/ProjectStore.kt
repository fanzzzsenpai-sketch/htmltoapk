package com.htmltoapk.pro.data

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class Project(
    val id: String,
    var name: String,
    val createdAt: Long,
    var updatedAt: Long,
    val dir: File
) {
    val indexFile: File get() = File(dir, "index.html")
    val cssFile: File get() = File(dir, "style.css")
    val jsFile: File get() = File(dir, "script.js")
    fun sizeBytes(): Long = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}

class ProjectStore(context: Context) {
    private val root = File(context.filesDir, "projects").apply { mkdirs() }
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }

    fun list(): List<Project> =
        root.listFiles()?.mapNotNull { read(it) }?.sortedByDescending { it.updatedAt } ?: emptyList()

    fun get(id: String): Project? =
        File(root, id).takeIf { it.isDirectory }?.let { read(it) }

    private fun read(dir: File): Project? = try {
        val j = JSONObject(File(dir, "project.json").readText())
        Project(dir.name, j.getString("name"), j.getLong("createdAt"), j.getLong("updatedAt"), dir)
    } catch (e: Exception) {
        null
    }

    private fun saveMeta(p: Project) {
        File(p.dir, "project.json").writeText(
            JSONObject()
                .put("name", p.name)
                .put("createdAt", p.createdAt)
                .put("updatedAt", p.updatedAt)
                .toString()
        )
    }

    fun touch(p: Project) {
        p.updatedAt = System.currentTimeMillis()
        saveMeta(p)
    }

    fun rename(p: Project, name: String) {
        p.name = name
        touch(p)
    }

    fun create(name: String, html: String, css: String = "", js: String = ""): Project {
        val id = UUID.randomUUID().toString().take(8)
        val dir = File(root, id).apply { mkdirs(); File(this, "assets").mkdirs() }
        File(dir, "index.html").writeText(html)
        File(dir, "style.css").writeText(css)
        File(dir, "script.js").writeText(js)
        val now = System.currentTimeMillis()
        return Project(id, name.ifBlank { "Untitled" }, now, now, dir).also { saveMeta(it) }
    }

    fun createFromTemplate(name: String, template: String): Project {
        val t = Templates.get(template)
        return create(name, t.html, t.css, t.js)
    }

    fun importHtml(name: String, html: String): Project = create(name, html)

    fun importZip(name: String, zip: File): Project {
        val p = create(name, "")
        val tmp = File(root, "${p.id}_tmp").apply { mkdirs() }
        try {
            unzip(zip, tmp)
            val index = tmp.walkTopDown().firstOrNull { it.name.equals("index.html", ignoreCase = true) }
                ?: throw IllegalArgumentException("index.html tidak ditemukan dalam ZIP")
            index.parentFile!!.copyRecursively(p.dir, overwrite = true)
        } catch (e: Exception) {
            p.dir.deleteRecursively()
            throw e
        } finally {
            tmp.deleteRecursively()
        }
        return p
    }

    fun duplicate(p: Project): Project {
        val id = UUID.randomUUID().toString().take(8)
        val dir = File(root, id)
        p.dir.copyRecursively(dir, overwrite = true)
        File(dir, "_preview.html").delete()
        val now = System.currentTimeMillis()
        return Project(id, "${p.name} (salinan)", now, now, dir).also { saveMeta(it) }
    }

    fun delete(p: Project) {
        p.dir.deleteRecursively()
    }

    fun exportZip(p: Project): File =
        File(exportDir, "${safeName(p.name)}.zip").also { out ->
            zipDir(p.dir, out) { f -> f.name == "project.json" || f.name == "_preview.html" }
        }
}

object HtmlBundler {
    private val VOID = setOf("meta", "link", "br", "img", "input", "hr", "source", "area", "base", "col", "embed", "wbr")

    /** Menggabungkan index.html dengan style.css dan script.js bila belum direferensikan. */
    fun bundle(dir: File): String {
        var html = File(dir, "index.html").takeIf { it.exists() }?.readText() ?: ""
        val css = File(dir, "style.css").takeIf { it.exists() }?.readText().orEmpty()
        val js = File(dir, "script.js").takeIf { it.exists() }?.readText().orEmpty()
        if (css.isNotBlank() && !html.contains("style.css")) {
            html = inject(html, "<style>\n$css\n</style>", before = "</head>")
        }
        if (js.isNotBlank() && !html.contains("script.js")) {
            html = inject(html, "<script>\n$js\n</script>", before = "</body>")
        }
        return html
    }

    private fun inject(html: String, block: String, before: String): String {
        val i = html.lowercase().lastIndexOf(before)
        return if (i >= 0) html.substring(0, i) + block + "\n" + html.substring(i) else html + "\n" + block
    }
}

fun safeName(s: String): String = s.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "app" }

fun zipDir(dir: File, out: File, skip: (File) -> Boolean = { false }) {
    ZipOutputStream(out.outputStream().buffered()).use { zos ->
        dir.walkTopDown().filter { it.isFile && !skip(it) }.forEach { f ->
            zos.putNextEntry(ZipEntry(f.relativeTo(dir).path.replace('\\', '/')))
            f.inputStream().use { it.copyTo(zos) }
            zos.closeEntry()
        }
    }
}

fun unzip(zip: File, dest: File) {
    val destPath = dest.canonicalPath
    ZipInputStream(zip.inputStream().buffered()).use { zis ->
        var e = zis.nextEntry
        while (e != null) {
            val out = File(dest, e.name)
            if (!out.canonicalPath.startsWith(destPath)) throw SecurityException("Path ZIP tidak aman: ${e.name}")
            if (e.isDirectory) {
                out.mkdirs()
            } else {
                out.parentFile?.mkdirs()
                out.outputStream().use { zis.copyTo(it) }
            }
            zis.closeEntry()
            e = zis.nextEntry
        }
    }
}
