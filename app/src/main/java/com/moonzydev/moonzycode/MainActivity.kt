package com.moonzydev.moonzycode

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.*
import android.content.Intent
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : Activity() {
    private lateinit var editor: WebView
    private lateinit var terminalOutput: TextView
    private var currentUri: Uri? = null
    private var shell: Process? = null
    private var shellInput: java.io.DataOutputStream? = null
    private val OPEN_FILE = 100
    private val SAVE_FILE = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(30,30,30)
        window.navigationBarColor = android.graphics.Color.rgb(30,30,30)
        buildUi()
        startShell()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(0xFF1E1E1E.toInt()) }
        val toolbar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(8,4,8,4) }
        val title = TextView(this).apply { text = "◈ MoonzyCode"; textSize = 18f; setTextColor(-1); setPadding(8,8,12,8) }
        toolbar.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        toolbar.addView(toolButton("Open") { openFile() })
        toolbar.addView(toolButton("Save") { saveFile() })
        toolbar.addView(toolButton("Run") { runCode() })
        root.addView(toolbar)
        val tabs = LinearLayout(this).apply { setPadding(10,5,10,5); setBackgroundColor(0xFF252526.toInt()) }
        tabs.addView(TextView(this).apply { text="  ●  Untitled"; textSize=13f; setTextColor(0xFF9CDCFE.toInt()) })
        root.addView(tabs)
        editor = WebView(this).apply {
            setBackgroundColor(0xFF1E1E1E.toInt())
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webChromeClient = WebChromeClient()
            addJavascriptInterface(EditorBridge(), "Android")
            loadUrl("file:///android_asset/editor.html")
        }
        root.addView(editor, LinearLayout.LayoutParams(-1,0,1f))
        val terminalHeader = LinearLayout(this).apply { setPadding(12,7,12,7); setBackgroundColor(0xFF252526.toInt()) }
        terminalHeader.addView(TextView(this).apply { text="TERMINAL  ·  Android shell"; setTextColor(0xFFCCCCCC.toInt()); textSize=12f })
        root.addView(terminalHeader)
        terminalOutput = TextView(this).apply {
            text = "MoonzyCode terminal ready. Commands run in Android's /system/bin/sh.\n"
            setTextColor(0xFFD4D4D4.toInt()); textSize=12f; setPadding(10,6,10,6)
            setBackgroundColor(0xFF111111.toInt())
        }
        val scroll = ScrollView(this).apply { addView(terminalOutput) }
        root.addView(scroll, LinearLayout.LayoutParams(-1,150))
        val commandRow = LinearLayout(this).apply { setPadding(7,5,7,7); setBackgroundColor(0xFF111111.toInt()) }
        val command = EditText(this).apply {
            hint="Enter command…"; setHintTextColor(0xFF777777.toInt()); setTextColor(-1)
            textSize=13f; setSingleLine(true); setPadding(8,4,8,4)
            setBackgroundColor(0xFF252526.toInt())
        }
        commandRow.addView(command, LinearLayout.LayoutParams(0,48,1f))
        commandRow.addView(toolButton("Send") { sendCommand(command.text.toString()); command.setText("") })
        command.setOnEditorActionListener { _,_,_ -> sendCommand(command.text.toString()); command.setText(""); true }
        root.addView(commandRow)
        setContentView(root)
    }

    private fun toolButton(label: String, action: () -> Unit) = Button(this).apply {
        text=label; textSize=11f; isAllCaps=false; setTextColor(-1)
        setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF333333.toInt()))
        setOnClickListener { action() }
    }

    private inner class EditorBridge {
        @JavascriptInterface fun save(content: String) { runOnUiThread { writeCurrent(content) } }
        @JavascriptInterface fun run(content: String) { runOnUiThread { sendCommand("cat > /data/local/tmp/moonzycode_script.py <<'MOONZY_EOF'\n$content\nMOONZY_EOF\npython /data/local/tmp/moonzycode_script.py") } }
    }

    private fun openFile() {
        val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="*/*" }
        startActivityForResult(i,OPEN_FILE)
    }
    private fun saveFile() {
        editor.evaluateJavascript("window.getCode()", null)
        editor.evaluateJavascript("window.AndroidSave()", null)
        if (currentUri == null) {
            val i=Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="text/plain"; putExtra(Intent.EXTRA_TITLE,"untitled.txt") }
            startActivityForResult(i,SAVE_FILE)
        }
    }
    private fun writeCurrent(content: String) {
        try {
            val uri=currentUri ?: return
            contentResolver.openOutputStream(uri,"wt")?.bufferedWriter()?.use { it.write(content) }
            toast("File saved")
        } catch (e: Exception) { toast("Save failed: ${e.message}") }
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=RESULT_OK || data?.data==null) return
        val uri=data.data!!
        if(requestCode==OPEN_FILE) {
            currentUri=uri
            try {
                val content=contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                val escaped=org.json.JSONObject.quote(content)
                editor.evaluateJavascript("window.setCode($escaped)",null)
                toast("File opened")
            } catch(e:Exception) { toast("Open failed: ${e.message}") }
        } else if(requestCode==SAVE_FILE) {
            currentUri=uri
            editor.evaluateJavascript("window.getCode()",null)
            editor.evaluateJavascript("window.AndroidSave()",null)
            toast("Choose Save again after opening a file, or use editor save bridge.")
        }
    }
    private fun startShell() {
        try {
            shell=ProcessBuilder("/system/bin/sh").redirectErrorStream(true).start()
            shellInput=java.io.DataOutputStream(shell!!.outputStream)
            Thread {
                BufferedReader(InputStreamReader(shell!!.inputStream)).useLines { lines ->
                    lines.forEach { line -> runOnUiThread { terminalOutput.append(line+"\n") } }
                }
            }.start()
        } catch(e:Exception) { terminalOutput.append("Shell unavailable: ${e.message}\n") }
    }
    private fun sendCommand(command:String) {
        if(command.isBlank()) return
        terminalOutput.append("$ $command\n")
        try { shellInput?.writeBytes(command+"\n"); shellInput?.flush() }
        catch(e:Exception) { terminalOutput.append("Command error: ${e.message}\n") }
    }
    private fun runCode() {
        editor.evaluateJavascript("window.getCode()", null)
        toast("Use the terminal to run the current file. Language runtimes must be installed separately.")
    }
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
    override fun onDestroy() { shell?.destroy(); super.onDestroy() }
}
