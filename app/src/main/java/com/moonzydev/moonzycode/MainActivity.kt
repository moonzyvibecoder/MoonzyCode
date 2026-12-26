package com.moonzydev.moonzycode

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var web: WebView
    private var currentUri: Uri? = null
    private var pendingSave = ""
    private var pendingSaveName = "untitled.txt"
    private val openRequest = 100
    private val saveRequest = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(9, 13, 22) // #090D16
        window.navigationBarColor = android.graphics.Color.rgb(17, 24, 39) // #111827
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        web = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.rgb(9, 13, 22))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.allowFileAccessFromFileURLs = false
            settings.allowUniversalAccessFromFileURLs = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.safeBrowsingEnabled = true
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val url = request?.url ?: return true
                    return !(url.scheme == "file" && url.path?.startsWith("/android_asset/") == true)
                }
            }
            addJavascriptInterface(EditorBridge(), "Android")
            loadUrl("file:///android_asset/editor.html")
        }
        setContentView(web)
    }

    private inner class EditorBridge {
        @JavascriptInterface fun openFile() { runOnUiThread { launchOpen() } }
        @JavascriptInterface fun save(content: String, name: String) { runOnUiThread { saveContent(content, name) } }
        @JavascriptInterface fun saveAs(content: String, name: String) {
            runOnUiThread { pendingSave = content; pendingSaveName = name; launchSaveAs() }
        }
        @JavascriptInterface fun terminal(command: String) { runOnUiThread { runSafeCommand(command) } }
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
        } else writeToUri(uri, content)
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
        } catch (e: Exception) { toast("Save failed: ${e.message}") }
    }

    private fun runSafeCommand(raw: String) {
        val command = raw.trim()
        val output = when {
            command == "help" -> "Safe commands: help, clear, pwd, whoami, date, echo <text>"
            command == "clear" -> "__CLEAR__"
            command == "pwd" -> "/storage/emulated/0"
            command == "whoami" -> "moonzy-user"
            command == "date" -> SimpleDateFormat("EEE MMM dd HH:mm:ss z yyyy", Locale.getDefault()).format(Date())
            command == "ls" -> "Use Explorer → Open to browse files on your device."
            command.startsWith("echo ") -> command.removePrefix("echo ")
            command.isEmpty() -> ""
            else -> "Command not available in the safe built-in terminal. Type 'help'."
        }
        val quoted = org.json.JSONObject.quote(output)
        web.evaluateJavascript("window.appendTerminal($quoted)", null)
    }

    @Deprecated("Deprecated in Android API; retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        try {
            contentResolver.takePersistableUriPermission(uri, data.flags and
                (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION))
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
            } catch (e: Exception) { toast("Open failed: ${e.message}") }
        } else if (requestCode == saveRequest) {
            currentUri = uri
            writeToUri(uri, pendingSave)
            pendingSave = ""
            pendingSaveName = "untitled.txt"
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }
}