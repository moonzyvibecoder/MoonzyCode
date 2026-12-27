package com.moonzydev.moonzycode

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.Spannable
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.regex.Pattern

class MainActivity : Activity() {
    private lateinit var auth: GitHubAuthManager
    private lateinit var api: GitHubApiClient
    private val executor = Executors.newCachedThreadPool()
    private val files = linkedMapOf<String, String>()
    private val openTabs = mutableListOf<String>()
    private var activeFile = "index.lua"
    private var currentUri: Uri? = null
    private var githubSha: String? = null
    private var ghOwner = ""
    private var ghRepo = ""
    private var ghPath = ""
    private var ghBranch = "main"
    private lateinit var root: LinearLayout
    private lateinit var editor: EditText
    private lateinit var lineNumbers: TextView
    private lateinit var tabsBar: LinearLayout
    private lateinit var explorerPanel: LinearLayout
    private lateinit var status: TextView
    private lateinit var output: TextView
    private lateinit var commandInput: EditText
    private lateinit var editorArea: LinearLayout
    private lateinit var toolbar: HorizontalScrollView
    private var terminalVisible = false
    private var wordWrap = false
    private var fontSize = 14f
    private var autoSave = true
    private var darkTheme = true
    private val bg = Color.rgb(9, 13, 22)
    private val panel = Color.rgb(17, 24, 39)
    private val border = Color.rgb(48, 61, 80)
    private val fg = Color.rgb(226, 232, 240)
    private val muted = Color.rgb(148, 163, 184)
    private val accent = Color.rgb(147, 125, 230)
    private val openRequest = 100
    private val saveRequest = 101
    private var pendingSave = ""
    private var pendingSaveName = "untitled.txt"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = GitHubAuthManager(this)
        api = GitHubApiClient(BuildConfig.GITHUB_CLIENT_ID)
        window.statusBarColor = bg
        window.navigationBarColor = panel
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        files["index.lua"] = "-- Welcome to MoonzyCode\nprint(\"Hello, MoonzyCode!\")\n"
        openTabs += activeFile
        buildInterface()
        renderEditor()
    }

    private fun buildInterface() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(10), dp(8), dp(10), dp(6))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(7), dp(8), dp(7))
            background = rounded(panel, 16)
        }
        val menu = button("☰", false) { showExplorer() }
        header.addView(menu, lp(42, 42))
        val brand = TextView(this).apply {
            text = "MoonzyCode\nCODE STUDIO"
            setTextColor(fg); textSize = 15f; typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(9), 0, 0, 0)
        }
        header.addView(brand, LinearLayout.LayoutParams(0, dp(46), 1f))
        header.addView(button("GitHub", false) { showGitHub() }, lp(-2, 40))
        header.addView(button("▶", true) { runCode() }, lp(48, 40))
        root.addView(header, lp(-1, 56))

        toolbar = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            setBackground(rounded(panel, 14))
            setPadding(dp(4), dp(3), dp(4), dp(3))
        }
        val tools = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        listOf(
            "＋ New" to { newFile() }, "Open" to { launchOpen() }, "Save" to { saveFile() },
            "Export" to { launchSaveAs() }, "Format" to { formatCode() }, "Find" to { showFind() },
            "Snippet" to { insertSnippet() }, "Preview" to { previewHtml() },
            "Console" to { toggleTerminal() }, "Settings" to { showSettings() }
        ).forEach { (label, action) -> tools.addView(button(label, false, action), LinearLayout.LayoutParams(-2, dp(40)).apply { marginEnd = dp(4) }) }
        toolbar.addView(tools)
        root.addView(toolbar, lp(-1, 48).apply { topMargin = dp(7) })

        val project = TextView(this).apply {
            text = "●  MY WORKSPACE     ›     $activeFile"
            setTextColor(muted); textSize = 11f; setPadding(dp(10), dp(10), dp(10), dp(7))
        }
        root.addView(project, lp(-1, 34))

        tabsBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(panel, 12)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        root.addView(tabsBar, lp(-1, 42).apply { bottomMargin = dp(6) })

        editorArea = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(Color.rgb(11, 17, 29), 14)
            setPadding(dp(3), dp(5), dp(3), dp(5))
        }
        lineNumbers = TextView(this).apply {
            text = "1"
            setTextColor(Color.rgb(91, 105, 130))
            textSize = fontSize - 2
            typeface = Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.END
            setPadding(dp(5), dp(7), dp(9), dp(8))
        }
        editorArea.addView(lineNumbers, lp(42, -1))
        editor = EditText(this).apply {
            setTextColor(fg)
            setHintTextColor(muted)
            hint = "-- Start coding..."
            textSize = fontSize
            typeface = Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(8), dp(7), dp(8), dp(12))
            setBackgroundColor(Color.TRANSPARENT)
            setSingleLine(false)
            isVerticalScrollBarEnabled = true
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setHorizontallyScrolling(!wordWrap)
        }
        editorArea.addView(editor, LinearLayout.LayoutParams(0, -1, 1f))
        root.addView(editorArea, LinearLayout.LayoutParams(-1, 0, 1f))

        output = TextView(this).apply {
            text = "MoonzyCode console ready. Type help."
            setTextColor(fg); textSize = 12f; typeface = Typeface.MONOSPACE
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackground(rounded(Color.rgb(5, 10, 18), 10))
        }
        commandInput = EditText(this).apply {
            hint = "help, ls, date, echo..."
            setTextColor(fg); setHintTextColor(muted); textSize = 13f
            singleLine = true; setPadding(dp(10), 0, dp(8), 0)
            setBackground(rounded(panel, 10))
            setOnEditorActionListener { _, _, _ -> executeCommand(); true }
        }
        val consoleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            addView(commandInput, LinearLayout.LayoutParams(0, dp(42), 1f))
            addView(button("Run", true) { executeCommand() }, lp(-2, 42).apply { leftMargin = dp(6) })
        }
        val consoleLabel = TextView(this).apply {
            text = "⌁ CONSOLE"; setTextColor(muted); textSize = 11f
            setPadding(dp(4), dp(7), dp(4), dp(4))
        }
        val consoleContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            addView(consoleLabel, lp(-1, 25))
            addView(output, lp(-1, 112))
            addView(consoleRow, lp(-1, 44).apply { topMargin = dp(5) })
        }
        root.addView(consoleContainer, lp(-1, -2).apply { topMargin = dp(6) })
        status = TextView(this).apply {
            text = "Ready     Lua     UTF-8                                      Ln 1, Col 1"
            setTextColor(fg); textSize = 10f
            setPadding(dp(10), dp(7), dp(10), dp(7))
            setBackground(rounded(panel, 9))
        }
        root.addView(status, lp(-1, 29).apply { topMargin = dp(6) })
        setContentView(root)

        editor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                files[activeFile] = s?.toString() ?: ""
                updateLineNumbers()
                updateStatus()
                highlightSyntax()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        editor.setOnSelectionChangedCompat { updateStatus() }
        explorerPanel = LinearLayout(this)
    }

    private fun renderEditor() {
        editor.setText(files[activeFile] ?: "")
        editor.setSelection(editor.text.length)
        renderTabs()
        updateLineNumbers()
        updateStatus()
        highlightSyntax()
    }

    private fun renderTabs() {
        tabsBar.removeAllViews()
        openTabs.toList().forEach { name ->
            val b = TextView(this).apply {
                text = (if (name == activeFile) "▰ " else "  ") + name + "  ×"
                textSize = 11f
                setTextColor(if (name == activeFile) Color.WHITE else muted)
                setPadding(dp(10), dp(10), dp(10), dp(8))
                setBackground(if (name == activeFile) rounded(Color.rgb(43, 48, 72), 9) else rounded(panel, 9))
                setOnClickListener {
                    if (name == activeFile) closeTab(name) else switchFile(name)
                }
            }
            tabsBar.addView(b, LinearLayout.LayoutParams(-2, -1).apply { marginEnd = dp(4) })
        }
    }

    private fun switchFile(name: String) {
        if (!files.containsKey(name)) return
        files[activeFile] = editor.text.toString()
        activeFile = name
        if (!openTabs.contains(name)) openTabs += name
        renderEditor()
    }

    private fun closeTab(name: String) {
        if (openTabs.size <= 1) return
        openTabs.remove(name)
        if (activeFile == name) activeFile = openTabs.last()
        renderEditor()
    }

    private fun updateLineNumbers() {
        val count = editor.text.toString().count { it == '\n' } + 1
        lineNumbers.text = (1..count).joinToString("\n")
    }

    private fun updateStatus() {
        val pos = editor.selectionStart.coerceAtLeast(0)
        val before = editor.text.toString().take(pos)
        val line = before.count { it == '\n' } + 1
        val col = before.length - (before.lastIndexOf('\n') + 1) + 1
        status.text = "Ready     ${languageName(activeFile)}     UTF-8                         Ln $line, Col $col"
    }

    private fun languageName(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "lua", "luau" -> "Lua/Luau"; "rs" -> "Rust"; "js", "mjs" -> "JavaScript"
        "ts" -> "TypeScript"; "py" -> "Python"; "kt" -> "Kotlin"; "java" -> "Java"
        "html", "htm" -> "HTML"; "css" -> "CSS"; "json" -> "JSON"; "xml" -> "XML"
        "md" -> "Markdown"; "sh" -> "Shell"; else -> "Plain Text"
    }

    private fun highlightSyntax() {
        val e = editor.text
        if (e.isEmpty()) return
        val patterns = listOf(
            Pattern.compile("//[^\\n]*|--[^\\n]*|#[^\\n]*") to Color.rgb(112, 132, 159),
            Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'") to Color.rgb(157, 211, 166),
            Pattern.compile("\\b( local |function|end|if|then|else|elseif|for|while|do|return|break|continue|and|or|not|nil|true|false|fn|let|mut|pub|use|struct|impl|const|var|class|import|from|def|print )\\b".replace(" ", "")) to Color.rgb(196, 169, 255),
            Pattern.compile("\\b\\d+(?:\\.\\d+)?\\b") to Color.rgb(255, 190, 130)
        )
        val start = editor.selectionStart
        val end = editor.selectionEnd
        patterns.forEach { (pattern, color) ->
            val matcher = pattern.matcher(e)
            while (matcher.find()) e.setSpan(ForegroundColorSpan(color), matcher.start(), matcher.end(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        editor.setSelection(start.coerceIn(0, e.length), end.coerceIn(0, e.length))
    }

    private fun newFile() {
        val input = EditText(this).apply { hint = "example.lua"; setText("untitled.lua"); setTextColor(fg) }
        AlertDialog.Builder(this).setTitle("New file").setView(input)
            .setNegativeButton("Cancel", null).setPositiveButton("Create") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotBlank() && !files.containsKey(name)) {
                    files[name] = ""; openTabs += name; switchFile(name)
                } else toast("Nama file kosong atau sudah ada")
            }.show()
    }

    private fun showExplorer() {
        val names = files.keys.toTypedArray()
        AlertDialog.Builder(this).setTitle("Explorer · Workspace")
            .setItems(names) { _, which -> switchFile(names[which]) }
            .setNeutralButton("New") { _, _ -> newFile() }
            .setPositiveButton("Manage") { _, _ -> manageFile() }
            .setNegativeButton("Open device") { _, _ -> launchOpen() }.show()
    }

    private fun manageFile() {
        val actions = arrayOf("Rename active file", "Duplicate active file", "Delete active file", "Save active file")
        AlertDialog.Builder(this).setTitle(activeFile).setItems(actions) { _, which ->
            when (which) {
                0 -> renameFile()
                1 -> { val copy = activeFile.substringBeforeLast(".", activeFile) + "-copy." + activeFile.substringAfterLast(".", "txt"); files[copy] = editor.text.toString(); openTabs += copy; switchFile(copy) }
                2 -> if (files.size > 1) { files.remove(activeFile); openTabs.remove(activeFile); activeFile = openTabs.lastOrNull() ?: files.keys.first(); if (!openTabs.contains(activeFile)) openTabs += activeFile; renderEditor() } else toast("Minimal satu file harus tersisa")
                3 -> saveFile()
            }
        }.show()
    }

    private fun renameFile() {
        val input = EditText(this).apply { setText(activeFile); setTextColor(fg) }
        AlertDialog.Builder(this).setTitle("Rename file").setView(input)
            .setNegativeButton("Cancel", null).setPositiveButton("Rename") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotBlank() && !files.containsKey(name)) {
                    val value = files.remove(activeFile) ?: ""
                    val index = openTabs.indexOf(activeFile)
                    files[name] = value; if (index >= 0) openTabs[index] = name
                    activeFile = name; renderEditor()
                } else toast("Nama tidak valid atau sudah dipakai")
            }.show()
    }

    private fun showFind() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(5), dp(12), 0) }
        val query = EditText(this).apply { hint = "Find text"; setTextColor(fg) }
        val replacement = EditText(this).apply { hint = "Replace with"; setTextColor(fg) }
        box.addView(query); box.addView(replacement)
        AlertDialog.Builder(this).setTitle("Find / Replace").setView(box)
            .setNegativeButton("Close", null)
            .setNeutralButton("Find next") { _, _ ->
                val index = editor.text.indexOf(query.text.toString(), editor.selectionEnd.coerceAtLeast(0))
                val found = if (index >= 0) index else editor.text.indexOf(query.text.toString())
                if (found >= 0 && query.text.isNotEmpty()) { editor.requestFocus(); editor.setSelection(found, found + query.text.length) } else toast("Text tidak ditemukan")
            }
            .setPositiveButton("Replace all") { _, _ ->
                if (query.text.isNotEmpty()) editor.setText(editor.text.toString().replace(query.text.toString(), replacement.text.toString()))
            }.show()
    }

    private fun formatCode() {
        val ext = activeFile.substringAfterLast('.', "").lowercase()
        try {
            if (ext == "json") {
                val obj = org.json.JSONTokener(editor.text.toString()).nextValue()
                val pretty = if (obj is JSONObject) obj.toString(4) else (obj as JSONArray).toString(4)
                editor.setText(pretty)
            } else editor.setText(editor.text.toString().lines().joinToString("\n") { it.trimEnd() }.replace(Regex("\\n{3,}"), "\n\n"))
            toast("Format selesai")
        } catch (e: Exception) { toast("Format gagal: ${e.message}") }
    }

    private fun insertSnippet() {
        val ext = activeFile.substringAfterLast('.', "").lowercase()
        val snippet = when (ext) {
            "lua", "luau" -> "local function greet(name)\n    print(\"Hello, \" .. name)\nend\n\ngreet(\"Developer\")"
            "rs" -> "fn main() {\n    println!(\"Hello, world!\");\n}"
            "py" -> "def main():\n    print(\"Hello, world!\")\n\nif __name__ == \"__main__\":\n    main()"
            "kt" -> "fun main() {\n    println(\"Hello, world!\")\n}"
            "html" -> "<!doctype html>\n<html>\n<body>\n    <h1>Hello world</h1>\n</body>\n</html>"
            else -> "// TODO: implement\n"
        }
        val a = editor.selectionStart.coerceAtLeast(0); val b = editor.selectionEnd.coerceAtLeast(a)
        editor.text.replace(a, b, snippet)
    }

    private fun runCode() {
        val ext = activeFile.substringAfterLast('.', "").lowercase()
        if (ext == "html" || ext == "htm") { previewHtml(); return }
        if (ext == "js" || ext == "mjs") {
            appendOutput("▶ Basic JavaScript output preview")
            val matches = Regex("console\\.(?:log|warn|error)\\s*\\(([^)]*)\\)").findAll(editor.text.toString())
            val lines = matches.map { it.groupValues[1].trim().removeSurrounding("\"").removeSurrounding("'") }.toList()
            if (lines.isEmpty()) appendOutput("No simple console.log calls found. Full JS runtime is not bundled.")
            else lines.forEach { appendOutput(it) }
        } else {
            appendOutput("Runner belum tersedia untuk ${languageName(activeFile)}. Editor dan syntax coloring tetap bisa digunakan.")
        }
        showConsole()
    }

    private fun previewHtml() {
        if (!activeFile.endsWith(".html", true) && !activeFile.endsWith(".htm", true)) { toast("Buka file HTML untuk preview"); return }
        val rendered = android.text.Html.fromHtml(editor.text.toString(), android.text.Html.FROM_HTML_MODE_COMPACT)
        val view = TextView(this).apply { text = rendered; textSize = 16f; setTextColor(Color.DKGRAY); setPadding(dp(16), dp(16), dp(16), dp(16)); setBackgroundColor(Color.WHITE) }
        AlertDialog.Builder(this).setTitle("HTML Preview (native text rendering)").setView(ScrollView(this).apply { addView(view) }).setPositiveButton("Close", null).show()
    }

    private fun toggleTerminal() { if (terminalVisible) hideConsole() else showConsole() }
    private fun showConsole() {
        terminalVisible = true
        val console = root.getChildAt(root.childCount - 2) as? LinearLayout
        console?.visibility = View.VISIBLE
        commandInput.requestFocus()
    }
    private fun hideConsole() {
        terminalVisible = false
        val console = root.getChildAt(root.childCount - 2) as? LinearLayout
        console?.visibility = View.GONE
    }

    private fun executeCommand() {
        val command = commandInput.text.toString().trim()
        if (command.isEmpty()) return
        appendOutput("› $command")
        val result = when {
            command == "help" -> "Safe commands: help, clear, pwd, whoami, date, ls, echo <text>"
            command == "clear" -> { output.text = ""; "" }
            command == "pwd" -> "/MoonzyCode/workspace"
            command == "whoami" -> "moonzy-user"
            command == "date" -> SimpleDateFormat("EEE MMM dd HH:mm:ss z yyyy", Locale.getDefault()).format(Date())
            command == "ls" -> files.keys.joinToString("   ")
            command.startsWith("echo ") -> command.removePrefix("echo ")
            else -> "Command unavailable in safe built-in console. Type help."
        }
        if (result.isNotEmpty()) appendOutput(result)
        commandInput.text.clear()
    }
    private fun appendOutput(value: String) { output.append("\n$value") }

    private fun showSettings() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), 0) }
        val size = EditText(this).apply { setText(fontSize.toInt().toString()); hint = "Font size (12-22)"; inputType = 2; setTextColor(fg) }
        val wrap = CheckBox(this).apply { text = "Word wrap"; isChecked = wordWrap; setTextColor(fg) }
        val save = CheckBox(this).apply { text = "Auto-save workspace"; isChecked = autoSave; setTextColor(fg) }
        val theme = CheckBox(this).apply { text = "Light theme"; isChecked = !darkTheme; setTextColor(fg) }
        box.addView(size); box.addView(wrap); box.addView(save); box.addView(theme)
        AlertDialog.Builder(this).setTitle("Editor settings").setView(box)
            .setNegativeButton("Cancel", null).setPositiveButton("Apply") { _, _ ->
                fontSize = (size.text.toString().toFloatOrNull() ?: 14f).coerceIn(12f, 22f)
                wordWrap = wrap.isChecked; autoSave = save.isChecked; darkTheme = !theme.isChecked
                editor.textSize = fontSize; editor.setHorizontallyScrolling(!wordWrap)
                editor.setTextColor(if (darkTheme) fg else Color.rgb(31, 41, 55))
                root.setBackgroundColor(if (darkTheme) bg else Color.rgb(238, 242, 247))
                toast("Settings applied")
            }.show()
    }

    private fun showGitHub() {
        val options = if (auth.getToken() == null) arrayOf("Login with GitHub Device Flow", "Login with Personal Access Token") else arrayOf("Browse repositories", "Logout")
        AlertDialog.Builder(this).setTitle("GitHub").setItems(options) { _, which ->
            if (auth.getToken() == null) {
                if (which == 0) beginDeviceLogin() else showPatLogin()
            } else if (which == 0) loadRepositories() else { auth.clearToken(); githubSha = null; toast("GitHub logout") }
        }.show()
    }

    private fun beginDeviceLogin() {
        toast("Meminta kode login GitHub…")
        executor.execute {
            try {
                val d = api.requestDeviceCode()
                runOnUiThread {
                    val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(10), dp(20), 0) }
                    val code = TextView(this).apply { text = d.userCode; textSize = 27f; gravity = Gravity.CENTER; setTextColor(fg); typeface = Typeface.DEFAULT_BOLD }
                    layout.addView(TextView(this).apply { text = "Buka github.com/login/device lalu masukkan kode:"; setTextColor(fg) })
                    layout.addView(code)
                    AlertDialog.Builder(this).setTitle("GitHub Device Login").setView(layout)
                        .setPositiveButton("Open GitHub") { _, _ -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(d.verificationUri))) }
                        .setNegativeButton("Close", null).show()
                }
                var interval = d.interval.coerceAtLeast(5)
                val deadline = System.currentTimeMillis() + d.expiresIn * 1000L
                while (System.currentTimeMillis() < deadline) {
                    Thread.sleep(interval * 1000L)
                    val response = api.pollDeviceToken(d.deviceCode)
                    when (response.optString("error")) {
                        "authorization_pending" -> Unit
                        "slow_down" -> interval += 5
                        "expired_token" -> throw IllegalStateException("Kode login kedaluwarsa")
                        "access_denied" -> throw IllegalStateException("Login ditolak")
                        "" -> {
                            val token = response.optString("access_token")
                            if (token.isNotBlank()) {
                                val user = api.verifyToken(token)
                                auth.saveToken(token)
                                runOnUiThread { toast("Login berhasil: @${user.optString("login")}") }
                                return@execute
                            }
                        }
                        else -> throw IllegalStateException(response.optString("error_description", "Login gagal"))
                    }
                }
                throw IllegalStateException("Kode login kedaluwarsa")
            } catch (e: Exception) { runOnUiThread { toast(e.message ?: "Login gagal") } }
        }
    }

    private fun showPatLogin() {
        val input = EditText(this).apply { hint = "github_pat_…"; inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD; setTextColor(fg) }
        AlertDialog.Builder(this).setTitle("Personal Access Token").setMessage("Token diverifikasi dan disimpan terenkripsi di perangkat.")
            .setView(input).setNegativeButton("Cancel", null).setPositiveButton("Login") { _, _ ->
                val token = input.text.toString().trim()
                executor.execute {
                    try { val user = api.verifyToken(token); auth.saveToken(token); runOnUiThread { toast("Login sebagai @${user.optString("login")}") } }
                    catch (e: Exception) { runOnUiThread { toast(e.message ?: "Token tidak valid") } }
                }
            }.show()
    }

    private fun loadRepositories() {
        executor.execute {
            try {
                val repos = api.listRepositories(auth.getToken() ?: error("Login GitHub terlebih dahulu"))
                val labels = Array(repos.length()) { i ->
                    val r = repos.getJSONObject(i)
                    (if (r.optBoolean("private")) "🔒 " else "") + r.optString("full_name") + " · " + r.optString("default_branch", "main")
                }
                runOnUiThread {
                    AlertDialog.Builder(this).setTitle("GitHub repositories").setItems(labels) { _, which ->
                        val r = repos.getJSONObject(which)
                        loadTree(r.optString("full_name").substringBefore("/"), r.optString("name"), r.optString("default_branch", "main"))
                    }.setNegativeButton("Close", null).show()
                }
            } catch (e: Exception) { runOnUiThread { toast(e.message ?: "Gagal memuat repository") } }
        }
    }

    private fun loadTree(owner: String, repo: String, branch: String) {
        executor.execute {
            try {
                val tree = api.getTree(auth.getToken() ?: error("Login terlebih dahulu"), owner, repo, branch)
                val entries = (0 until tree.length()).map { tree.getJSONObject(it) }.filter { it.optString("type") == "blob" }
                val labels = entries.map { it.optString("path") }.toTypedArray()
                runOnUiThread {
                    AlertDialog.Builder(this).setTitle("$owner/$repo · $branch").setItems(labels) { _, which ->
                        openGitHubFile(owner, repo, labels[which], branch)
                    }.setNegativeButton("Back") { _, _ -> loadRepositories() }.show()
                }
            } catch (e: Exception) { runOnUiThread { toast(e.message ?: "Gagal memuat file") } }
        }
    }

    private fun openGitHubFile(owner: String, repo: String, path: String, branch: String) {
        executor.execute {
            try {
                val file = api.getFile(auth.getToken() ?: error("Login terlebih dahulu"), owner, repo, path, branch)
                githubSha = file.sha; ghOwner = owner; ghRepo = repo; ghPath = path; ghBranch = branch
                runOnUiThread {
                    val name = path.substringAfterLast("/")
                    if (!files.containsKey(name)) openTabs += name
                    files[name] = file.content
                    activeFile = name
                    renderEditor()
                    toast("GitHub file opened: $path")
                    showCommitDialog()
                }
            } catch (e: Exception) { runOnUiThread { toast(e.message ?: "Gagal membuka file") } }
        }
    }

    private fun showCommitDialog() {
        val message = EditText(this).apply { hint = "Commit message"; setTextColor(fg) }
        AlertDialog.Builder(this).setTitle("Commit $ghPath").setView(message)
            .setNegativeButton("Later", null).setPositiveButton("Commit") { _, _ ->
                val msg = message.text.toString().trim()
                if (msg.isNotBlank()) commitGitHub(msg)
            }.show()
    }

    private fun commitGitHub(message: String) {
        val content = editor.text.toString()
        executor.execute {
            try {
                val result = api.commitFile(auth.getToken() ?: error("Login terlebih dahulu"), ghOwner, ghRepo, ghPath, ghBranch, message, content, githubSha)
                githubSha = result.optJSONObject("content")?.optString("sha")
                runOnUiThread { toast("Commit berhasil: ${ghPath.substringAfterLast("/")}") }
            } catch (e: Exception) { runOnUiThread { toast(e.message ?: "Commit gagal") } }
        }
    }

    private fun launchOpen() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }
        startActivityForResult(intent, openRequest)
    }
    private fun saveFile() {
        files[activeFile] = editor.text.toString()
        val uri = currentUri
        if (uri == null) { pendingSave = editor.text.toString(); pendingSaveName = activeFile; launchSaveAs() }
        else writeUri(uri, editor.text.toString())
    }
    private fun launchSaveAs() {
        pendingSave = editor.text.toString(); pendingSaveName = activeFile
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"; putExtra(Intent.EXTRA_TITLE, pendingSaveName) }
        startActivityForResult(intent, saveRequest)
    }
    private fun writeUri(uri: Uri, content: String) {
        try { contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(content) }; toast("File saved") }
        catch (e: Exception) { toast("Save failed: ${e.message}") }
    }

    @Deprecated("Deprecated for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        try { contentResolver.takePersistableUriPermission(uri, data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)) } catch (_: Exception) {}
        if (requestCode == openRequest) {
            currentUri = uri
            try {
                val content = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
                val name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "opened.txt"
                files[name] = content; activeFile = name; if (!openTabs.contains(name)) openTabs += name
                renderEditor(); toast("File opened")
            } catch (e: Exception) { toast("Open failed: ${e.message}") }
        } else if (requestCode == saveRequest) {
            currentUri = uri; writeUri(uri, pendingSave)
        }
    }

    private fun button(label: String, primary: Boolean, action: () -> Unit): TextView =
        TextView(this).apply {
            text = label; gravity = Gravity.CENTER; textSize = 12f
            setTextColor(Color.WHITE); typeface = if (primary) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setPadding(dp(11), 0, dp(11), 0)
            setBackground(rounded(if (primary) accent else Color.rgb(35, 48, 66), 10))
            setOnClickListener { action() }
        }

    private fun rounded(color: Int, radius: Int): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), border) }
    private fun lp(w: Int, h: Int) = LinearLayout.LayoutParams(if (w == -1) -1 else if (w == -2) -2 else dp(w), if (h == -1) -1 else if (h == -2) -2 else dp(h))
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun onDestroy() { executor.shutdownNow(); super.onDestroy() }
}
