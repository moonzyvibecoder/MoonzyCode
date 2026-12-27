# MoonzyCode

A lightweight Android code editor built with Kotlin and a local WebView editor.

## Implemented features

- Multi-file editor tabs and an Explorer backed by browser local storage.
- Workspace state and editor files persist across normal app restarts.
- Create, rename, duplicate, close, and delete editor files.
- Open documents through Android's Storage Access Framework and save changes back to the selected document.
- Each opened document is tracked separately for saving.
- Find next, replace selected match, replace all, JSON formatting, comment/uncomment, auto-indent, word wrap, font-size and theme settings.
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
4. The custom Gradle task creates app/build/outputs/apk/debug/MoonzyCode.apk; the default Android Studio Build APK action still names its output app-debug.apk.
5. The GitHub Actions workflow copies the output to MoonzyCode.apk and uploads that named artifact. GitHub Release assets also use MoonzyCode.apk.

This is a debug build for testing, not a signed Play Store production release. The app currently targets ARM64 (arm64-v8a) devices.

## Current limitations

- The editor is a lightweight textarea with basic token highlighting, not Monaco or CodeMirror.
- Language labels and file icons do not mean that each language has a compiler or full language-server support.
- JavaScript execution is limited to basic JavaScript; Node.js, npm, Python, Kotlin, language servers, and debugger integration are not included.
- HTML preview supports local HTML content; it is not a full browser.
- Workspace files in local storage and external Android documents are separate until you open or export/save them.
- Test on a physical Android device before treating a build as stable.
