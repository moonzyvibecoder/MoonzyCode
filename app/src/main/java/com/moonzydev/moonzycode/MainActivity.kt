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
import android.view.KeyEvent
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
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
    private val bg = Color.rgb(30, 30, 30)
    private val panel = Color.rgb(37, 37, 38)
    private val border = Color.rgb(55, 55, 56)
    private val fg = Color.rgb(212, 212, 212)
    private val muted = Color.rgb(145, 145, 145)
    private val accent = Color.rgb(0, 122, 204)
    private val openRequest = 100
    private val saveRequest = 101
    private var pendingSave = ""
    private var pendingSaveName = "untitled.txt"
    private val undoStack = ArrayDeque<String>()
    private val redoStack = ArrayDeque<String>()
    private var beforeEdit = ""
    private var suppressHistory = false
    private var restoringWorkspace = false
    private val workspacePrefs by lazy { getSharedPreferences("moonzy_workspace", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = GitHubAuthManager(this)
        api = GitHubApiClient(BuildConfig.GITHUB_CLIENT_ID)
        window.statusBarColor = bg
        window.navigationBarColor = panel
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        if (!restoreWorkspace()) files["index.lua"] = "-- Welcome to MoonzyCode\nprint(\"Hello, MoonzyCode!\")\n"
        if (!files.containsKey(activeFile)) activeFile = files.keys.firstOrNull() ?: "index.lua"
        if (openTabs.isEmpty()) openTabs += activeFile
        buildInterface()
        renderEditor()
    }

    private fun buildInterface() {
        // VS Code-inspired mobile layout: flat surfaces, compact controls, editor-first.
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
            setBackgroundColor(panel)
        }
        val brand = TextView(this).apply {
            text = "MoonzyCode"
            setTextColor(fg)
            textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        header.addView(brand, LinearLayout.LayoutParams(0, dp(48), 1f))
        header.addView(topAction("＋") { newFile() }, lp(42, 42))
        header.addView(topAction("▣") { launchOpen() }, lp(42, 42))
        header.addView(topAction("↥") { saveFile() }, lp(42, 42))
        header.addView(topAction("▶") { runCode() }, lp(42, 42))
        header.addView(topAction("⋯") { showCommandMenu() }, lp(42, 42))
        root.addView(header, lp(-1, 48))

        val workspace = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(bg)
        }
        val activityRail = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            setBackgroundColor(panel)
            setPadding(0, dp(6), 0, 0)
        }
        activityRail.addView(railAction("▤", "Explorer") { showExplorer() }, lp(42, 48))
        activityRail.addView(railAction("⌕", "Find") { showFind() }, lp(42, 48))
        activityRail.addView(railAction("⑂", "GitHub") { showGitHub() }, lp(42, 48))
        val railSpacer = View(this)
        activityRail.addView(railSpacer, LinearLayout.LayoutParams(1, 0, 1f))
        activityRail.addView(railAction("⚙", "Settings") { showSettings() }, lp(42, 48))
        workspace.addView(activityRail, lp(42, -1))

        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }
        val breadcrumb = TextView(this).apply {
            text = "WORKSPACE   /   $activeFile"
            setTextColor(muted)
            textSize = 11f
            setPadding(dp(12), dp(8), dp(8), dp(8))
            setBackgroundColor(bg)
        }
        main.addView(breadcrumb, lp(-1, 32))

        tabsBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(panel)
            setPadding(dp(4), 0, dp(4), 0)
        }
        main.addView(HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(tabsBar, LinearLayout.LayoutParams(-2, -1))
        }, lp(-1, 40))

        editorArea = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(bg)
        }
        lineNumbers = TextView(this).apply {
            text = "1"
            setTextColor(Color.rgb(105, 113, 125))
            textSize = fontSize - 2
            typeface = Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.END
            setPadding(dp(7), dp(10), dp(10), dp(8))
            setBackgroundColor(bg)
        }
        editorArea.addView(lineNumbers, lp(42, -1))
        editor = EditText(this).apply {
            setTextColor(fg)
            setHintTextColor(muted)
            hint = "-- Start coding..."
            textSize = fontSize
            typeface = Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(5), dp(10), dp(10), dp(12))
            setBackgroundColor(Color.TRANSPARENT)
            setSingleLine(false)
            isVerticalScrollBarEnabled = true
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            setHorizontallyScrolling(!wordWrap)
        }
        editorArea.addView(editor, LinearLayout.LayoutParams(0, -1, 1f))
        main.addView(editorArea, LinearLayout.LayoutParams(-1, 0, 1f))
        workspace.addView(main, LinearLayout.LayoutParams(0, -1, 1f))
        root.addView(workspace, LinearLayout.LayoutParams(-1, 0, 1f))

        output = TextView(this).apply {
            text = "Terminal ready. Type help."
            setTextColor(fg)
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(Color.rgb(24, 26, 31))
        }
        commandInput = EditText(this).apply {
            hint = "Enter command..."
            setTextColor(fg)
            setHintTextColor(muted)
            textSize = 13f
            setSingleLine(true)
            setPadding(dp(10), 0, dp(8), 0)
            setBackgroundColor(panel)
            setOnEditorActionListener { _, _, _ -> executeCommand(); true }
        }
        val consoleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(4), dp(8), dp(6))
            setBackgroundColor(Color.rgb(24, 26, 31))
            addView(commandInput, LinearLayout.LayoutParams(0, dp(38), 1f))
            addView(topAction("Run") { executeCommand() }, lp(54, 38))
        }
        val consoleLabel = TextView(this).apply {
            text = "TERMINAL"
            setTextColor(muted)
            textSize = 10f
            setPadding(dp(10), dp(8), dp(10), dp(5))
            setBackgroundColor(Color.rgb(24, 26, 31))
        }
        val consoleContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            addView(consoleLabel, lp(-1, 26))
            addView(output, lp(-1, 100))
            addView(consoleRow, lp(-1, 48))
        }
        root.addView(consoleContainer, lp(-1, -2))

        status = TextView(this).apply {
            text = "Ready     Lua     UTF-8                         Ln 1, Col 1"
            setTextColor(Color.WHITE)
            textSize = 10f
            setPadding(dp(9), dp(5), dp(9), dp(5))
            setBackgroundColor(Color.rgb(0, 105, 135))
        }
        root.addView(status, lp(-1, 24))
        setContentView(root)

        editor.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) { beforeEdit = s?.toString().orEmpty() }
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                files[activeFile] = s?.toString() ?: ""
                updateLineNumbers(); updateStatus(); highlightSyntax()
            }
            override fun afterTextChanged(s: Editable?) {
                val now = s?.toString().orEmpty()
                if (!suppressHistory && beforeEdit != now) {
                    undoStack.addLast(beforeEdit)
                    while (undoStack.size > 100) undoStack.removeFirst()
                    redoStack.clear()
                }
                if (autoSave && !restoringWorkspace) persistWorkspace()
            }
        })
        editor.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
            val ctrl = event.isCtrlPressed || event.isMetaPressed
            when {
                ctrl && keyCode == KeyEvent.KEYCODE_S -> { saveFile(); true }
                ctrl && keyCode == KeyEvent.KEYCODE_F -> { showFind(); true }
                ctrl && keyCode == KeyEvent.KEYCODE_Z -> { undo(); true }
                ctrl && keyCode == KeyEvent.KEYCODE_Y -> { redo(); true }
                ctrl && event.isShiftPressed && keyCode == KeyEvent.KEYCODE_P -> { showCommandPalette(); true }
                keyCode == KeyEvent.KEYCODE_TAB -> { replaceSelection("    "); true }
                keyCode == KeyEvent.KEYCODE_ENTER -> { insertIndentedNewline(); true }
                else -> false
            }
        }
        editor.setOnTouchListener { _, event ->
            if (event.action == android.view.MotionEvent.ACTION_UP) editor.post { updateStatus() }
            false
        }
        editor.setOnScrollChangeListener { _, _, scrollY, _, _ -> lineNumbers.scrollTo(0, scrollY) }
        explorerPanel = LinearLayout(this)
    }

    private fun showCommandMenu() {
        val menu = android.widget.PopupMenu(this, root.getChildAt(0))
        val actions = listOf(
            "New File" to { newFile() },
            "Open File" to { launchOpen() },
            "Save" to { saveFile() },
            "Save As / Export" to { launchSaveAs() },
            "Format Document" to { formatCode() },
            "Find / Replace" to { showFind() },
            "Insert Snippet" to { insertSnippet() },
            "HTML Preview" to { previewHtml() },
            "Toggle Terminal" to { toggleTerminal() },
            "GitHub" to { showGitHub() },
            "Settings" to { showSettings() }
        )
        actions.forEachIndexed { index, item -> menu.menu.add(0, index, index, item.first) }
        menu.setOnMenuItemClickListener { item ->
            actions.getOrNull(item.itemId)?.second?.invoke()
            true
        }
        menu.show()
    }

    private fun topAction(label: String, action: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = 16f
            setTextColor(fg)
            setPadding(dp(4), 0, dp(4), 0)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { action() }
        }

    private fun railAction(label: String, description: String, action: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            contentDescription = description
            gravity = Gravity.CENTER
            textSize = 21f
            setTextColor(muted)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { action() }
        }

    private fun renderEditor() {
        suppressHistory = true
        editor.setText(files[activeFile] ?: "")
        editor.setSelection(editor.text.length)
        suppressHistory = false
        undoStack.clear(); redoStack.clear()
        renderTabs(); updateLineNumbers(); updateStatus(); highlightSyntax(); persistWorkspace()
    }

    private fun renderTabs() {
        tabsBar.removeAllViews()
        openTabs.toList().forEach { name ->
            val active = name == activeFile
            val tab = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), 0, dp(8), 0)
                setBackgroundColor(if (active) bg else panel)
            }
            val title = TextView(this).apply {
                text = name
                textSize = 12f
                setTextColor(if (active) fg else muted)
                setPadding(0, dp(8), dp(8), dp(8))
                setOnClickListener { switchFile(name) }
            }
            val close = TextView(this).apply {
                text = "×"
                textSize = 16f
                setTextColor(muted)
                setPadding(dp(4), dp(5), 0, dp(5))
                setOnClickListener { closeTab(name) }
            }
            tab.addView(title)
            tab.addView(close)
            tab.setOnClickListener { switchFile(name) }
            tabsBar.addView(tab, LinearLayout.LayoutParams(-2, -1))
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
        "ts", "tsx", "jsx" -> "TypeScript"; "py" -> "Python"; "kt", "kts" -> "Kotlin"; "java" -> "Java"
        "c" -> "C"; "h" -> "C Header"; "cpp", "cc", "cxx", "hpp" -> "C++"; "cs" -> "C#"
        "go" -> "Go"; "php" -> "PHP"; "sql" -> "SQL"; "dart" -> "Dart"; "swift" -> "Swift"
        "html", "htm" -> "HTML"; "css" -> "CSS"; "json" -> "JSON"; "xml" -> "XML"
        "yaml", "yml" -> "YAML"; "toml" -> "TOML"; "md" -> "Markdown"; "sh" -> "Shell"; else -> "Plain Text"
    }

    private fun highlightSyntax() {
        val text = editor.text
        if (text.isEmpty()) return
        text.getSpans(0, text.length, ForegroundColorSpan::class.java).forEach { text.removeSpan(it) }
        val ext = activeFile.substringAfterLast('.', "").lowercase()
        val commentPattern = when (ext) {
            "py", "sh", "rb", "yaml", "yml", "toml" -> "#[^\\n]*"
            "html", "htm", "xml" -> "<!--[\\s\\S]*?-->"
            "css" -> "/\\*[\\s\\S]*?\\*/"
            else -> "//[^\\n]*|--[^\\n]*"
        }
        val keywords = when (ext) {
            "lua", "luau" -> "and|break|do|else|elseif|end|false|for|function|if|in|local|nil|not|or|repeat|return|then|true|until|while|continue|export|type"
            "rs" -> "as|async|await|break|const|continue|crate|else|enum|extern|false|fn|for|if|impl|in|let|loop|match|mod|move|mut|pub|ref|return|self|static|struct|super|trait|true|type|unsafe|use|where|while"
            "py" -> "and|as|assert|async|await|break|class|continue|def|del|elif|else|except|False|finally|for|from|global|if|import|in|is|lambda|None|nonlocal|not|or|pass|raise|return|True|try|while|with|yield"
            "js", "mjs", "ts", "tsx", "jsx" -> "async|await|break|case|catch|class|const|continue|debugger|default|delete|do|else|export|extends|false|finally|for|from|function|if|import|in|instanceof|let|new|null|of|return|static|super|switch|this|throw|true|try|typeof|var|void|while|yield|interface|type|enum|implements|public|private"
            "kt" -> "as|break|class|continue|do|else|false|for|fun|if|in|interface|is|null|object|package|return|super|this|throw|true|try|typealias|val|var|when|while|suspend|data|sealed|override"
            "java" -> "abstract|assert|boolean|break|byte|case|catch|char|class|const|continue|default|do|double|else|enum|extends|final|finally|float|for|if|implements|import|instanceof|int|interface|long|native|new|null|package|private|protected|public|return|short|static|super|switch|this|throw|throws|try|void|while"
            else -> "break|case|class|const|continue|default|else|false|for|function|if|import|let|new|null|return|true|try|var|while"
        }
        val patterns = listOf(
            Pattern.compile(commentPattern) to Color.rgb(106, 153, 85),
            Pattern.compile("\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|`[^`]*`") to Color.rgb(206, 145, 120),
            Pattern.compile("\\b($keywords)\\b") to Color.rgb(86, 156, 214),
            Pattern.compile("\\b\\d+(?:\\.\\d+)?\\b") to Color.rgb(181, 206, 168),
            Pattern.compile("\\b[A-Z][A-Z0-9_]{2,}\\b") to Color.rgb(78, 201, 176)
        )
        val selectionStart = editor.selectionStart
        val selectionEnd = editor.selectionEnd
        patterns.forEach { (pattern, color) ->
            val matcher = pattern.matcher(text)
            while (matcher.find()) text.setSpan(ForegroundColorSpan(color), matcher.start(), matcher.end(), Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        editor.setSelection(selectionStart.coerceIn(0, text.length), selectionEnd.coerceIn(0, text.length))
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
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(4), dp(8), dp(4)); setBackgroundColor(bg) }
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(explorerAction("New File") { newFile() }, LinearLayout.LayoutParams(0, dp(40), 1f))
        actions.addView(explorerAction("New Folder") { createFolder() }, LinearLayout.LayoutParams(0, dp(40), 1f))
        actions.addView(explorerAction("Open") { launchOpen() }, LinearLayout.LayoutParams(0, dp(40), 1f))
        content.addView(actions)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val folders = sortedSetOf<String>()
        files.keys.forEach { path ->
            val parent = path.substringBeforeLast('/', "")
            if (parent.isNotEmpty()) {
                val parts = parent.split("/")
                parts.indices.forEach { i -> folders.add(parts.take(i + 1).joinToString("/")) }
            }
        }
        folders.forEach { folder ->
            val depth = folder.count { it == '/' }
            list.addView(TextView(this).apply {
                text = "▸  " + folder.substringAfterLast('/') + "/"
                setTextColor(Color.rgb(190, 190, 190)); textSize = 12f
                setPadding(dp(8 + depth * 12), dp(8), dp(4), dp(8))
                setOnClickListener { createFileIn(folder) }
            }, lp(-1, 34))
        }
        files.keys.sorted().forEach { path ->
            val parent = path.substringBeforeLast('/', "")
            val depth = if (parent.isEmpty()) 0 else parent.count { it == '/' } + 1
            list.addView(TextView(this).apply {
                text = "   " + path.substringAfterLast('/')
                setTextColor(if (path == activeFile) Color.WHITE else fg); textSize = 13f
                setPadding(dp(8 + depth * 12), dp(8), dp(4), dp(8))
                if (path == activeFile) setBackgroundColor(Color.rgb(55, 55, 56))
                setOnClickListener { switchFile(path) }
                setOnLongClickListener { switchFile(path); manageFile(); true }
            }, lp(-1, 36))
        }
        content.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))
        AlertDialog.Builder(this).setTitle("EXPLORER").setView(content)
            .setPositiveButton("Done", null).setNeutralButton("Manage active") { _, _ -> manageFile() }.show()
    }

    private fun explorerAction(label: String, action: () -> Unit) = TextView(this).apply {
        text = label; gravity = Gravity.CENTER; textSize = 11f; setTextColor(fg); setOnClickListener { action() }
    }

    private fun createFolder() {
        val input = EditText(this).apply { hint = "src/components"; setTextColor(fg) }
        AlertDialog.Builder(this).setTitle("Create folder").setView(input)
            .setNegativeButton("Cancel", null).setPositiveButton("Create") { _, _ ->
                val folder = input.text.toString().trim().trim('/')
                if (folder.isNotBlank() && !folder.contains("..")) {
                    files.putIfAbsent("$folder/.keep", "")
                    persistWorkspace()
                    showExplorer()
                } else toast("Invalid folder path")
            }.show()
    }

    private fun createFileIn(folder: String) {
        val input = EditText(this).apply { hint = "file.lua"; setTextColor(fg) }
        AlertDialog.Builder(this).setTitle("New file in $folder").setView(input)
            .setNegativeButton("Cancel", null).setPositiveButton("Create") { _, _ ->
                val leaf = input.text.toString().trim().substringAfterLast('/')
                val path = "$folder/$leaf"
                if (leaf.isNotBlank() && !files.containsKey(path)) {
                    files[path] = ""; openTabs += path; switchFile(path)
                } else toast("Invalid or duplicate filename")
            }.show()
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
        val query = EditText(this).apply { hint = "Find in file"; setTextColor(fg) }
        val replacement = EditText(this).apply { hint = "Replace with"; setTextColor(fg) }
        val matchCase = CheckBox(this).apply { text = "Match case"; setTextColor(fg) }
        box.addView(query); box.addView(replacement); box.addView(matchCase)
        AlertDialog.Builder(this).setTitle("Find / Replace")
            .setNeutralButton("Find next") { _, _ ->
                val q = query.text.toString()
                val src = editor.text.toString()
                val hay = if (matchCase.isChecked) src else src.lowercase()
                val needle = if (matchCase.isChecked) q else q.lowercase()
                val next = if (q.isEmpty()) -1 else hay.indexOf(needle, editor.selectionEnd.coerceAtLeast(0))
                val found = if (next >= 0) next else if (q.isEmpty()) -1 else hay.indexOf(needle)
                if (found >= 0) { editor.requestFocus(); editor.setSelection(found, found + q.length) } else toast("No match")
            }
            .setPositiveButton("Replace all") { _, _ ->
                val q = query.text.toString()
                if (q.isNotEmpty()) {
                    val src = editor.text.toString()
                    val result = if (matchCase.isChecked) src.replace(q, replacement.text.toString())
                        else Regex(Regex.escape(q), RegexOption.IGNORE_CASE).replace(src, replacement.text.toString())
                    editor.setText(result)
                }
            }
            .setNegativeButton("Workspace search") { _, _ -> showWorkspaceSearch(query.text.toString()) }
            .setView(box).show()
    }

    private fun showWorkspaceSearch(initial: String = "") {
        val input = EditText(this).apply { hint = "Search all workspace files"; setText(initial); setTextColor(fg) }
        AlertDialog.Builder(this).setTitle("Search Workspace").setView(input)
            .setNegativeButton("Cancel", null).setPositiveButton("Search") { _, _ ->
                val q = input.text.toString()
                if (q.isBlank()) return@setPositiveButton
                val matches = mutableListOf<Triple<String, Int, String>>()
                files.forEach { (path, source) -> source.lines().forEachIndexed { index, line ->
                    if (line.contains(q, ignoreCase = true)) matches.add(Triple(path, index + 1, line.trim()))
                } }
                if (matches.isEmpty()) { toast("No matches"); return@setPositiveButton }
                val labels = matches.map { it.first + ":" + it.second + "  " + it.third.take(64) }.toTypedArray()
                AlertDialog.Builder(this).setTitle(matches.size.toString() + " results").setItems(labels) { _, which ->
                    val (path, line, _) = matches[which]
                    switchFile(path)
                    val offset = editor.text.toString().lines().take(line - 1).sumOf { it.length + 1 }
                    editor.setSelection(offset.coerceIn(0, editor.length()))
                    editor.requestFocus()
                }.setPositiveButton("Close", null).show()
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
        if (!activeFile.endsWith(".html", true) && !activeFile.endsWith(".htm", true)) {
            toast("Open an HTML file to preview")
            return
        }
        val preview = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = WebViewClient()
            loadDataWithBaseURL("https://moonzycode.local/", editor.text.toString(), "text/html", "UTF-8", null)
        }
        val dialog = AlertDialog.Builder(this).setTitle("Preview · " + activeFile)
            .setView(preview).setPositiveButton("Close", null).create()
        dialog.setOnDismissListener { preview.destroy() }
        dialog.show()
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.96).toInt(), (resources.displayMetrics.heightPixels * 0.82).toInt())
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


    private fun undo() {
        if (undoStack.isEmpty()) { toast("Nothing to undo"); return }
        val current = editor.text.toString()
        val old = undoStack.removeLast()
        redoStack.addLast(current)
        suppressHistory = true; editor.setText(old); editor.setSelection(editor.length()); suppressHistory = false
    }

    private fun redo() {
        if (redoStack.isEmpty()) { toast("Nothing to redo"); return }
        val current = editor.text.toString()
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        suppressHistory = true; editor.setText(next); editor.setSelection(editor.length()); suppressHistory = false
    }

    private fun replaceSelection(value: String) {
        val start = editor.selectionStart.coerceAtLeast(0)
        val end = editor.selectionEnd.coerceAtLeast(start)
        editor.text.replace(start, end, value)
    }

    private fun insertIndentedNewline() {
        val cursor = editor.selectionStart.coerceAtLeast(0)
        val source = editor.text.toString()
        val lineStart = source.lastIndexOf('\n', (cursor - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val line = source.substring(lineStart, cursor)
        val indent = line.takeWhile { it == ' ' || it == '\t' }
        val extra = if (line.trimEnd().endsWith("{") || line.trimEnd().endsWith("[") || line.trimEnd().endsWith("(")) "    " else ""
        replaceSelection("\n$indent$extra")
    }

    private fun persistWorkspace() {
        if (restoringWorkspace) return
        val json = JSONObject()
        files.forEach { (path, content) -> json.put(path, content) }
        workspacePrefs.edit().putString("files", json.toString()).putString("active", activeFile)
            .putString("tabs", JSONArray(openTabs).toString()).apply()
    }

    private fun restoreWorkspace(): Boolean {
        return try {
            val raw = workspacePrefs.getString("files", null) ?: return false
            val json = JSONObject(raw)
            restoringWorkspace = true
            files.clear()
            json.keys().forEach { key -> files[key] = json.optString(key, "") }
            activeFile = workspacePrefs.getString("active", "index.lua") ?: "index.lua"
            openTabs.clear()
            val savedTabs = JSONArray(workspacePrefs.getString("tabs", "[]"))
            for (i in 0 until savedTabs.length()) {
                val name = savedTabs.optString(i)
                if (files.containsKey(name) && !openTabs.contains(name)) openTabs.add(name)
            }
            if (files.isEmpty()) files["index.lua"] = ""
            if (!files.containsKey(activeFile)) activeFile = files.keys.first()
            if (openTabs.isEmpty()) openTabs.add(activeFile)
            restoringWorkspace = false
            true
        } catch (_: Exception) {
            restoringWorkspace = false
            false
        }
    }

    private fun showCommandPalette() {
        val commands = listOf("New File", "Open File", "Save", "Save As", "Find", "Search Workspace", "Format", "Snippet", "Undo", "Redo", "Terminal", "HTML Preview", "GitHub", "Settings")
        val input = EditText(this).apply { hint = "Type a command..."; setTextColor(fg) }
        val list = ListView(this)
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, commands)
        list.adapter = adapter
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { adapter.filter.filter(s) }
            override fun afterTextChanged(s: Editable?) {}
        })
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(input, lp(-1, 48)); addView(list, LinearLayout.LayoutParams(-1, dp(280))) }
        val dialog = AlertDialog.Builder(this).setTitle("Command Palette").setView(content).setNegativeButton("Close", null).create()
        list.setOnItemClickListener { _, _, position, _ ->
            val command = adapter.getItem(position).orEmpty()
            dialog.dismiss()
            when (command) {
                "New File" -> newFile(); "Open File" -> launchOpen(); "Save" -> saveFile(); "Save As" -> launchSaveAs()
                "Find" -> showFind(); "Search Workspace" -> showWorkspaceSearch(); "Format" -> formatCode(); "Snippet" -> insertSnippet()
                "Undo" -> undo(); "Redo" -> redo(); "Terminal" -> toggleTerminal(); "HTML Preview" -> previewHtml()
                "GitHub" -> showGitHub(); "Settings" -> showSettings()
            }
        }
        dialog.show()
    }

    private fun button(label: String, primary: Boolean, action: () -> Unit): TextView =
        TextView(this).apply {
            text = label
            gravity = Gravity.CENTER
            textSize = 12f
            setTextColor(if (primary) Color.WHITE else fg)
            typeface = if (primary) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            setPadding(dp(10), 0, dp(10), 0)
            setBackgroundColor(if (primary) accent else panel)
            setOnClickListener { action() }
        }

    private fun rounded(color: Int, radius: Int): android.graphics.drawable.GradientDrawable =
        android.graphics.drawable.GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), border) }
    private fun lp(w: Int, h: Int) = LinearLayout.LayoutParams(if (w == -1) -1 else if (w == -2) -2 else dp(w), if (h == -1) -1 else if (h == -2) -2 else dp(h))
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    override fun onDestroy() { executor.shutdownNow(); super.onDestroy() }
}
