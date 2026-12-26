package com.moonzydev.moonzycode

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : Activity() {
    private lateinit var web: WebView
    private var currentUri: Uri? = null
    private var pendingSave = ""
    private var pendingSaveName = "untitled.txt"
    private var shell: Process? = null
    private var shellInput: java.io.DataOutputStream? = null
    private val openRequest = 100
    private val saveRequest = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(21, 23, 32)
        window.navigationBarColor = android.graphics.Color.rgb(17, 18, 24)
        web = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.rgb(17, 18, 24))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            addJavascriptInterface(EditorBridge(), "Android")
            loadUrl("file:///android_asset/editor.html")
        }
        setContentView(web)
        startShell()
    }

    private inner class EditorBridge {
        @JavascriptInterface fun openFile() { runOnUiThread { launchOpen() } }
        @JavascriptInterface fun save(content: String, name: String) { runOnUiThread { saveContent(content, name) } }
        @JavascriptInterface fun saveAs(content: String, name: String) { runOnUiThread { pendingSave = content; pendingSaveName = name; launchSaveAs() } }
        @JavascriptInterface fun terminal(command: String) { runOnUiThread { sendCommand(command) } }
    }

    private fun launchOpen() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        startActivityForResult(intent, openRequest)
    }

    private fun saveContent(content: String, name: String) {
        val uri = currentUri
        if (uri == null) {
            pendingSave = content
            pendingSaveName = name
            launchSaveAs()
            return
        }
        writeToUri(uri, content)
    }

    private fun launchSaveAs() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, pendingSaveName)
        }
        startActivityForResult(intent, saveRequest)
    }

    private fun writeToUri(uri: Uri, content: String) {
        try {
            contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(content) }
            toast("File saved")
        } catch (e: Exception) {
            toast("Save failed: ${e.message}")
        }
    }

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                (data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
            )
        } catch (_: Exception) { }
        if (requestCode == openRequest) {
            currentUri = uri
            try {
                val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "opened-file.txt"
                val quoted = org.json.JSONObject.quote(content)
                val quotedName = org.json.JSONObject.quote(name)
                web.evaluateJavascript("window.setCode($quoted);window.setFileName($quotedName)", null)
                toast("File opened")
            } catch (e: Exception) {
                toast("Open failed: ${e.message}")
            }
        } else if (requestCode == saveRequest) {
            currentUri = uri
            writeToUri(uri, pendingSave)
            pendingSave = ""
            pendingSaveName = "untitled.txt"
        }
    }

    private fun startShell() {
        try {
            shell = ProcessBuilder("/system/bin/sh").redirectErrorStream(true).start()
            shellInput = java.io.DataOutputStream(shell!!.outputStream)
            val process = shell!!
            Thread {
                BufferedReader(InputStreamReader(process.inputStream)).useLines { lines ->
                    lines.forEach { line ->
                        val quoted = org.json.JSONObject.quote(line)
                        runOnUiThread { web.evaluateJavascript("window.appendTerminal($quoted)", null) }
                    }
                }
            }.start()
        } catch (e: Exception) {
            val quoted = org.json.JSONObject.quote("Shell unavailable: ${e.message}")
            web.post { web.evaluateJavascript("window.appendTerminal($quoted)", null) }
        }
    }

    private fun sendCommand(command: String) {
        if (command.isBlank()) return
        try {
            shellInput?.write((command + "\n").toByteArray(Charsets.UTF_8))
            shellInput?.flush()
        } catch (e: Exception) {
            val quoted = org.json.JSONObject.quote("Command error: ${e.message}")
            web.evaluateJavascript("window.appendTerminal($quoted)", null)
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        shell?.destroy()
        web.destroy()
        super.onDestroy()
    }
}