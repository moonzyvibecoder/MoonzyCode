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

class MainActivity : Activity() {
    private lateinit var web: WebView
    private val fileUris = mutableMapOf<String, Uri>()
    private var pendingSave = ""
    private var pendingSaveName = "untitled.txt"
    private val openRequest = 100
    private val saveRequest = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        restoreDocumentUris()

        window.statusBarColor = android.graphics.Color.rgb(30, 30, 30)
        window.navigationBarColor = android.graphics.Color.rgb(37, 37, 38)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }

        web = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.rgb(30, 30, 30))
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
        @JavascriptInterface
        fun openFile() {
            runOnUiThread { launchOpen() }
        }

        @JavascriptInterface
        fun save(content: String, name: String) {
            runOnUiThread { saveContent(content, name) }
        }

        @JavascriptInterface
        fun saveAs(content: String, name: String) {
            runOnUiThread {
                pendingSave = content
                pendingSaveName = safeDocumentName(name)
                launchSaveAs()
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
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
            )
        }
        startActivityForResult(intent, openRequest)
    }

    private fun notifySaveResult(name: String, content: String, success: Boolean) {
        val quotedName = JSONObject.quote(name)
        val quotedContent = JSONObject.quote(content)
        web.evaluateJavascript(
            "window.onAndroidSaveResult($quotedName,$quotedContent,$success)",
            null
        )
    }

    private fun saveContent(content: String, rawName: String) {
        val name = safeDocumentName(rawName)
        val uri = fileUris[name]
        if (uri == null || !writeToUri(uri, content)) {
            pendingSave = content
            pendingSaveName = name
            launchSaveAs()
        } else {
            notifySaveResult(name, content, true)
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
            val detail = e.message ?: "storage error"
            toast("Save failed: $detail")
            false
        }
    }

    private fun rememberDocumentUri(name: String, uri: Uri) {
        fileUris[name] = uri
        getSharedPreferences("document_uris", MODE_PRIVATE)
            .edit()
            .putString(name, uri.toString())
            .apply()
    }

    private fun restoreDocumentUris() {
        getSharedPreferences("document_uris", MODE_PRIVATE).all.forEach { (name, value) ->
            if (value is String) {
                try {
                    fileUris[name] = Uri.parse(value)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun displayName(uri: Uri): String {
        var cursor: Cursor? = null
        try {
            cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    return safeDocumentName(cursor.getString(index) ?: "opened-file.txt")
                }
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
            try {
                contentResolver.takePersistableUriPermission(uri, persistable)
            } catch (_: Exception) {
            }
        }
    }

    @Deprecated("Deprecated Android document-picker callback retained for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) {
            if (requestCode == saveRequest) {
                notifySaveResult(pendingSaveName, pendingSave, false)
                pendingSave = ""
                pendingSaveName = "untitled.txt"
            }
            return
        }

        val uri = data.data!!
        takeUriPermission(uri, data.flags)

        if (requestCode == openRequest) {
            val name = displayName(uri)
            try {
                val content = contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?: throw IllegalStateException("Could not read the selected file")

                rememberDocumentUri(name, uri)
                val quotedContent = JSONObject.quote(content)
                val quotedName = JSONObject.quote(name)
                web.evaluateJavascript(
                    "window.setCode($quotedContent);window.setFileName($quotedName)",
                    null
                )
                toast("Opened $name")
            } catch (e: Exception) {
                val detail = e.message ?: "read error"
                toast("Open failed: $detail")
            }
        } else if (requestCode == saveRequest) {
            val name = pendingSaveName
            val content = pendingSave
            val success = writeToUri(uri, content)
            if (success) rememberDocumentUri(name, uri)
            notifySaveResult(name, content, success)
            pendingSave = ""
            pendingSaveName = "untitled.txt"
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }
}
