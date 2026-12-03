package com.htmltoapk.pro.ui

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.Toast
import androidx.core.content.FileProvider
import com.htmltoapk.pro.editor.EditorActivity
import com.htmltoapk.pro.editor.PreviewActivity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Efek tekan: scale turun saat disentuh dan kembali saat dilepas. */
fun View.glassPress() {
    setOnTouchListener { v, e ->
        when (e.action) {
            MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.95f).scaleY(0.95f).alpha(0.85f).setDuration(90).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(160).start()
        }
        false
    }
}

fun View.show(visible: Boolean) {
    visibility = if (visible) View.VISIBLE else View.GONE
}

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun Context.askText(title: String, initial: String = "", onOk: (String) -> Unit) {
    val input = EditText(this).apply {
        setText(initial)
        setSingleLine()
        inputType = InputType.TYPE_CLASS_TEXT
        setPadding(dp(20), dp(12), dp(20), dp(12))
    }
    AlertDialog.Builder(this)
        .setTitle(title)
        .setView(input)
        .setPositiveButton("OK") { _, _ -> onOk(input.text.toString().trim()) }
        .setNegativeButton("Batal", null)
        .show()
}

fun Context.shareFile(file: File, mime: String) {
    val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType(mime)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startActivity(Intent.createChooser(send, "Bagikan ${file.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun Context.openEditor(projectId: String) {
    startActivity(Intent(this, EditorActivity::class.java).putExtra("id", projectId))
}

fun Context.openPreview(projectId: String) {
    startActivity(Intent(this, PreviewActivity::class.java).putExtra("id", projectId))
}

fun fmtDate(t: Long): String = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date(t))

fun kb(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "${bytes / 1024} KB"
    else -> "$bytes B"
}
