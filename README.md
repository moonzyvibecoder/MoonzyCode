# MoonzyCode

A lightweight Android code editor built with Kotlin and a local WebView editor UI.

## Working features

- Multi-file editor tabs and an in-app Explorer.
- Local workspace persistence through WebView storage, so files and open tabs survive normal app restarts.
- Create, rename, duplicate, close, and delete editor files.
- Android Storage Access Framework integration for opening files and saving them back to the selected document.
- Per-file document URI tracking, so saving one tab does not overwrite the last file opened in another tab.
- Find next, replace selected match, JSON formatting, comment/uncomment, auto-indent, word wrap, font-size and theme settings.
- HTML preview for local .html files.
- JavaScript runner for basic JavaScript snippets. It is not Node.js and does not support npm packages or native modules.
- A real, restricted workspace terminal. It performs file operations inside MoonzyCode's private app workspace; it is not a general Android shell.

## Workspace terminal commands

- help, clear, pwd, whoami, date, ls
- mkdir <folder>
- touch <file>
- cat <file>
- write <file> <text>
- echo <text>

Terminal file operations are confined to the app-private workspace directory. They do not access arbitrary device paths or run arbitrary shell commands.

## Build a debug APK

1. Open the repository in Android Studio.
2. Install Android SDK Platform 35 and use JDK 17.
3. Run gradle :app:assembleDebug (or use Build > Build APK(s)).
4. The output is app/build/outputs/apk/debug/app-debug.apk.

The GitHub Actions workflow also builds a debug APK and uploads it as an artifact. Debug APKs are for testing, not Play Store release builds.

## Current limitations

- The editor uses a lightweight textarea/highlighter implementation, not Monaco or CodeMirror.
- JavaScript execution is basic; Node.js, npm, Python, Kotlin, language servers, and debugger integration are not included.
- The built-in terminal is intentionally restricted to MoonzyCode's private workspace, not a full Linux environment.
- Workspace files and files opened through Android's document picker are separate storage locations; use Open/Save to exchange files between them.
- Test on a physical Android device before treating a build as stable.
