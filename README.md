# MoonzyCode

An offline-first Android code editor built with Kotlin, WebView, and the embedded Ace editor engine.

## Implemented features

- Multi-file editor tabs and an Explorer backed by browser local storage.
- Workspace state and editor files persist across normal app restarts.
- Create, rename, duplicate, close, and delete editor files.
- Open documents through Android's Storage Access Framework and save changes back to the selected document.
- Each opened document is tracked separately for saving.
- Ace editor engine with syntax highlighting, line numbers, bracket matching, code folding, selection, autocomplete, and language-aware editing.
- Language modes for JavaScript, TypeScript, HTML, CSS, JSON, Python, Java, Kotlin, Lua, Luau, XML, Markdown, YAML, SQL, Shell, Rust, and Go.
- Lua/Luau syntax highlighting and starter snippets, including Roblox-oriented examples. These are editing modes, not Luau execution or Roblox Studio integration.
- Explorer folder tree with collapsible folders, nested workspace file paths, and workspace filtering.
- HTML preview controls for refresh and mobile/tablet/fit viewport widths, including horizontal scrolling for wider device previews.
- Find next, replace selected match, replace all, JSON/HTML/XML/SVG/CSS formatting, comment/uncomment, auto-indent, word wrap, font-size and theme settings.
- Go to Line with Ctrl+G and a touch toolbar action.
- All editor runtime assets are bundled locally; editing and autocomplete do not require a network connection.
- Insertable code snippets for supported starter templates.
- HTML preview in a sandboxed iframe.
- Basic JavaScript execution in a sandboxed iframe. This is not Node.js and does not include npm, native modules, or a debugger.
- Workspace console commands that operate on the editor's own local workspace.

## Workspace console

Commands operate on files shown in the MoonzyCode Explorer. They do not execute arbitrary Android/Linux shell commands.

- help, clear, pwd, date, ls
- touch <file> — create a workspace file and open it.
- cat <file> — print a workspace file in the console.
- write <file> <text> — create or replace a file's contents.
- open <file> — switch to an existing workspace file.
- mv <old> <new> — rename a workspace file.
- save — invoke the normal save flow for the active file.

The workspace is stored in WebView local storage. Use Open or Export to exchange files with folders and providers on the Android device.

## Build

1. Open the repository in Android Studio.
2. Install Android SDK Platform 35 and use JDK 17.
3. Run gradle :app:buildMoonzyCodeApk to create MoonzyCode.apk (or use Build > Build APK(s) for the default app-debug.apk).
4. The custom Gradle task creates app/build/outputs/moonzycode/MoonzyCode.apk.
5. The GitHub Actions workflow uploads that named artifact. GitHub Release assets also use MoonzyCode.apk.

This is a debug build for testing, not a signed Play Store production release. The app currently targets ARM64 (arm64-v8a) devices.

## Current limitations

- The editor uses Ace, not Monaco or CodeMirror; language-server intelligence and full IDE refactoring are not included.
- Syntax modes and autocomplete do not mean that each language has a compiler, runtime, or full language-server support.
- JavaScript execution is limited to basic browser JavaScript; Node.js, npm, Python/Kotlin execution, language servers, and debugger integration are not included.
- HTML preview supports local HTML content; it is not a full browser.
- Workspace files in local storage and external Android documents are separate until you open or export/save them.
- Test on a physical Android device before treating a build as stable.
