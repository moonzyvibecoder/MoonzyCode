package com.moonzydev.moonzycode

import android.app.Activity
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var web: WebView
    private val fileUris = mutableMapOf<String, Uri>()
    private var pendingSave = ""
    private var pendingSaveName = "untitled.txt"
    private val openRequest = 100
    private val saveRequest = 101
    private val workspaceDir: File by lazy { File(filesDir, "workspace").apply { mkdirs() } }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        restoreDocumentUris()
        window.statusBarColor = android.graphics.Color.rgb(12, 15, 20)
        window.navigationBarColor = android.graphics.Color.rgb(18, 23, 32)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }

        web = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.rgb(12, 15, 20))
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
        @JavascriptInterface fun save(content: String, name: String) {
            runOnUiThread { saveContent(content, name) }
        }
        @JavascriptInterface fun saveAs(content: String, name: String) {
            runOnUiThread {
                pendingSave = content
                pendingSaveName = safeDocumentName(name)
                launchSaveAs()
            }
        }
        @JavascriptInterface fun terminal(command: String) {
            runOnUiThread { runWorkspaceCommand(command) }
        }
        @JavascriptInterface fun saveWorkspaceFile(name: String, content: String) {
            runOnUiThread {
                try {
                    val file = workspaceTarget(safeDocumentName(name))
                    file.parentFile?.mkdirs()
                    file.writeText(content, Charsets.UTF_8)
                    sendTerminal("Saved to app workspace: " + file.name)
                } catch (e: Exception) {
                    sendTerminal("Save failed: " + (e.message ?: "workspace error"))
                }
            }
        }
    }

    private fun safeDocumentName(raw: String): String {
        val name = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        return name.takeIf { it.isNotBlank() && it != "." && it != ".." } ?: "untitled.txt"
    }

    private fun launchOpen() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, openRequest)
    }

    private fun saveContent(content: String, rawName: String) {
        val name = safeDocumentName(rawName)
        val uri = fileUris[name]
        if (uri == null || !writeToUri(uri, content)) {
            pendingSave = content
            pendingSaveName = name
            launchSaveAs()
        }
    }

    private fun launchSaveAs() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
            putExtra(Intent.EXTRA_TITLE, pendingSaveName)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, saveRequest)
    }

    private fun writeToUri(uri: Uri, content: String): Boolean {
        return try {
            val stream = contentResolver.openOutputStream(uri, "wt")
                ?: throw IllegalStateException("Storage provider did not open the file")
            stream.bufferedWriter(Charsets.UTF_8).use { it.write(content) }
            toast("Saved to device")
            true
        } catch (e: Exception) {
            toast("Save failed: ${e.message ?: "storage error"}")
            false
        }
    }

    private fun rememberDocumentUri(name: String, uri: Uri) {
        fileUris[name] = uri
        getSharedPreferences("document_uris", MODE_PRIVATE).edit()
            .putString(name, uri.toString()).apply()
    }

    private fun restoreDocumentUris() {
        val saved = getSharedPreferences("document_uris", MODE_PRIVATE).all
        saved.forEach { (name, value) ->
            if (value is String) {
                try { fileUris[name] = Uri.parse(value) } catch (_: Exception) { }
            }
        }
    }

    private fun sendTerminal(message: String) {
        web.evaluateJavascript("window.appendTerminal(" + JSONObject.quote(message) + ")", null)
    }

    private fun runWorkspaceCommand(raw: String) {
        val input = raw.trim()
        if (input.isEmpty()) return
        val command = input.substringBefore(' ')
        val rest = input.substringAfter(' ', "").trim()
        val output = try {
            when (command) {
                "help" -> "Workspace commands:\nhelp, clear, pwd, whoami, date, ls\nmkdir <folder>, touch <file>, cat <file>, open <file>\nwrite <file> <text>, echo <text>, save\nFiles stay inside MoonzyCode's private workspace."
                "clear" -> "__CLEAR__"
                "pwd" -> workspaceDir.canonicalPath
                "whoami" -> "moonzy-user (Android app sandbox)"
                "date" -> SimpleDateFormat("EEE MMM dd HH:mm:ss z yyyy", Locale.getDefault()).format(Date())
                "ls" -> {
                    val entries = workspaceDir.listFiles()?.sortedBy { it.name }.orEmpty()
                    if (entries.isEmpty()) "(workspace is empty)"
                    else entries.joinToString("\n") { if (it.isDirectory) it.name + "/" else it.name }
                }
                "mkdir" -> {
                    if (rest.isBlank()) "Usage: mkdir <folder>"
                    else {
                        val dir = workspaceTarget(rest)
                        if (dir.exists()) "Already exists: $rest"
                        else if (dir.mkdirs()) "Created directory: $rest" else "Could not create directory"
                    }
                }
                "touch" -> {
                    if (rest.isBlank()) "Usage: touch <file>"
                    else {
                        val file = workspaceTarget(rest)
                        if (file.exists()) "Already exists: $rest"
                        else {
                            file.parentFile?.mkdirs()
                            if (file.createNewFile()) "Created file: $rest" else "Could not create file"
                        }
                    }
                }
                "cat" -> {
                    if (rest.isBlank()) "Usage: cat <file>"
                    else {
                        val file = workspaceTarget(rest)
                        if (!file.isFile) "File not found: $rest"
                        else if (file.length() > 256_000) "File too large to print (limit 256 KB)"
                        else file.readText(Charsets.UTF_8)
                    }
                }
                "open" -> {
                    if (rest.isBlank()) "Usage: open <file>"
                    else {
                        val file = workspaceTarget(rest)
                        if (!file.isFile) "File not found: $rest"
                        else if (file.length() > 512_000) "File too large to open (limit 512 KB)"
                        else {
                            val name = JSONObject.quote(file.name)
                            val content = JSONObject.quote(file.readText(Charsets.UTF_8))
                            web.evaluateJavascript("window.loadWorkspaceFile(" + name + "," + content + ")", null)
                            "Opened " + file.name + " in editor"
                        }
                    }
                }
                "write" -> {
                    val name = rest.substringBefore(' ')
                    val value = rest.substringAfter(' ', "")
                    if (name.isBlank() || value.isEmpty()) "Usage: write <file> <text>"
                    else {
                        val file = workspaceTarget(name)
                        file.parentFile?.mkdirs()
                        file.writeText(value, Charsets.UTF_8)
                        "Wrote " + value.length + " characters to " + name
                    }
                }
                "echo" -> rest
                else -> "Unknown command: $command. Type help."
            }
        } catch (e: Exception) {
            "Error: " + (e.message ?: e.javaClass.simpleName)
        }
        sendTerminal(output)
    }

    private fun workspaceTarget(raw: String): File {
        val name = raw.trim().removeSurrounding("\"").removeSurrounding("'")
        require(name.isNotBlank()) { "A file or folder name is required" }
        val root = workspaceDir.canonicalFile
        val target = File(root, name).canonicalFile
        require(target.path.startsWith(root.path + File.separator)) {
            "Path must stay inside the MoonzyCode workspace"
        }
        return target
    }

    private fun displayName(uri: Uri): String {
        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) return safeDocumentName(cursor.getString(index) ?: "opened-file.txt")
            }
        } catch (_: Exception) {
        } finally {
            cursor?.close()
        }
        return safeDocumentName(uri.lastPathSegment ?: "opened-file.txt")
    }

    private fun takeUriPermission(uri: Uri, flags: Int) {
        val persistable = flags and
            (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        if (persistable != 0) {
            try { contentResolver.takePersistableUriPermission(uri, persistable) } catch (_: Exception) { }
        }
    }

    @Deprecated("Deprecated Android document-picker callback retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        takeUriPermission(uri, data.flags)

        if (requestCode == openRequest) {
            val name = displayName(uri)
            try {
                val content = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: throw IllegalStateException("Could not read the selected file")
                rememberDocumentUri(name, uri)
                val quoted = JSONObject.quote(content)
                val quotedName = JSONObject.quote(name)
                web.evaluateJavascript("window.setCode($quoted);window.setFileName($quotedName)", null)
                toast("Opened $name")
            } catch (e: Exception) {
                toast("Open failed: ${e.message ?: "read error"}")
            }
        } else if (requestCode == saveRequest) {
            val name = pendingSaveName
            if (writeToUri(uri, pendingSave)) rememberDocumentUri(name, uri)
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
