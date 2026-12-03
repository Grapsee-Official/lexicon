package com.lexicon

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.EditText
import androidx.activity.ComponentActivity
import java.util.concurrent.CountDownLatch

/**
 * Debug-only controlled PROCESS_TEXT host. Launches the real public Android
 * intent and accepts the Activity result in the originating Activity.
 * Does not emulate any named third-party application's behavior.
 */
class Phase1ProcessTextHost : ComponentActivity() {
    private lateinit var editor: EditText
    private var readOnly = true
    private val requestCode = 701
    val returned = CountDownLatch(1)
    @Volatile var responseCode: Int? = null
        private set
    @Volatile var responseText: String? = null
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        editor = EditText(this)
        editor.setSingleLine(false)
        setContentView(editor)
    }

    @Suppress("DEPRECATION")
    fun processSelection(value: String, readOnly: Boolean) {
        this.readOnly = readOnly
        editor.setText(value)
        editor.setSelection(0, editor.length())
        val selected = editor.text.subSequence(editor.selectionStart, editor.selectionEnd).toString()
        val request = Intent(Intent.ACTION_PROCESS_TEXT).apply {
            type = "text/plain"
            setPackage(packageName)
            putExtra(Intent.EXTRA_PROCESS_TEXT, selected)
            putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, readOnly)
        }
        startActivityForResult(request, requestCode)
    }

    fun editorText(): String = editor.text.toString()

    @Deprecated("Intent result contract is intentionally exercised for PROCESS_TEXT.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != this.requestCode) return
        responseCode = resultCode
        responseText = data?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
        if (!readOnly && resultCode == Activity.RESULT_OK) {
            responseText?.let { replacement ->
                val start = minOf(editor.selectionStart, editor.selectionEnd)
                val end = maxOf(editor.selectionStart, editor.selectionEnd)
                if (start >= 0 && end <= editor.length()) editor.text.replace(start, end, replacement)
            }
        }
        returned.countDown()
    }
}
