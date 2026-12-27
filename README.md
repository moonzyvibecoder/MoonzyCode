# MoonzyCode

A lightweight Android code editor built with Kotlin and a local WebView editor UI.

## Working features

- Multi-file editor tabs and an in-app Explorer.
- Persistent editor workspace stored locally by the app.
- Create, rename, duplicate, close, and delete editor files.
- Android Storage Access Framework integration for opening files and saving them back to the selected document.
- Per-file document URI tracking, so saving one tab does not overwrite the last file opened in another tab.
- Find next, replace selected match, JSON formatting, comment/uncomment, auto-indent, word wrap, font-size and theme settings.
- HTML preview for local .html files.
- Basic JavaScript runner for browser JavaScript snippets; it is not Node.js and does not support npm packages or native modules.
- Workspace console commands operate on the actual persistent editor files: help, clear, pwd, date, ls, touch, cat, write, open, and mv.

## Workspace console

The console is a small command interface for MoonzyCode's own editor workspace, not an Android/Linux shell.

Examples:
- touch app.js — create a file and open it.
- write app.js console.log("hello") — replace that file's contents.
- cat app.js — print its current contents.
- open app.js — open the file in the editor.
- mv app.js main.js — rename the file.
- ls — list current workspace files.

## Build a debug APK

1. Open the repository in Android Studio.
2. Install Android SDK Platform 35 and use JDK 17.
3. Run gradle :app:assembleDebug (or use Build > Build APK(s)).
4. The output is app/build/outputs/apk/debug/app-debug.apk.

GitHub Actions builds a debug APK for pull requests and uploads it as an artifact. Merges to main also publish a GitHub Release containing the debug APK. Debug APKs are for testing, not Play Store release builds.

## Current limitations

- The editor uses a lightweight textarea/highlighter implementation, not Monaco or CodeMirror.
- JavaScript execution is basic; Node.js, npm, Python, Kotlin, language servers, and debugger integration are not included.
- Workspace files are stored in the app's local editor storage; files opened through Android's document picker are external documents. Use Open/Save to exchange files between them.
- Test on a physical Android device before treating a build as stable.
