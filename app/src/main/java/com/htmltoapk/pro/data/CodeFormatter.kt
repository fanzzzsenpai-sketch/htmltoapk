package com.htmltoapk.pro.data

/** Formatter sederhana berbasis indentasi. Tidak memahami string yang mengandung kurung. */
object CodeFormatter {
    private val VOID = setOf("meta", "link", "br", "img", "input", "hr", "source", "area", "base", "col", "embed", "wbr")
    private val openTag = Regex("<([a-zA-Z][\\w-]*)(\\s[^>]*)?(?<!/)>")
    private val closeTag = Regex("</[a-zA-Z]")

    fun format(text: String, type: String): String =
        if (type == "html") formatHtml(text) else formatBraces(text)

    private fun formatBraces(src: String): String {
        val out = StringBuilder()
        var depth = 0
        for (raw in src.lines().map { it.trim() }) {
            if (raw.isEmpty()) {
                out.append('\n')
                continue
            }
            val closesFirst = raw.startsWith("}") || raw.startsWith("]")
            val indent = (depth - if (closesFirst) 1 else 0).coerceAtLeast(0)
            out.append("  ".repeat(indent)).append(raw).append('\n')
            val opens = raw.count { it == '{' || it == '[' }
            val closes = raw.count { it == '}' || it == ']' }
            depth = (depth + opens - closes).coerceAtLeast(0)
        }
        return out.toString().trimEnd() + "\n"
    }

    private fun formatHtml(src: String): String {
        val out = StringBuilder()
        var depth = 0
        for (raw in src.lines().map { it.trim() }) {
            if (raw.isEmpty()) {
                out.append('\n')
                continue
            }
            val startsClose = raw.startsWith("</")
            val indent = (depth - if (startsClose) 1 else 0).coerceAtLeast(0)
            out.append("  ".repeat(indent)).append(raw).append('\n')
            val opens = openTag.findAll(raw).count { it.groupValues[1].lowercase() !in VOID }
            val closes = closeTag.findAll(raw).count()
            depth = (depth + opens - closes).coerceAtLeast(0)
        }
        return out.toString().trimEnd() + "\n"
    }
}
