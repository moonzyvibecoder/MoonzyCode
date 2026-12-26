# MoonzyCode

Starter Android Studio project for a VS Code-inspired mobile code editor.

## Target
- Minimum Android: 8.0 / API 26
- Native ABI filter: `arm64-v8a` only
- Kotlin + Android Views + WebView editor
- File open via Android Storage Access Framework
- Integrated interactive Android shell (`/system/bin/sh`)

## Build
1. Open this folder in Android Studio (recent version).
2. Allow Gradle sync and install the Android SDK Platform 35.
3. Connect an ARM64 Android device or use an ARM64 emulator.
4. Build > Build Bundle(s) / APK(s) > Build APK(s).

The APK's native ABI filter is arm64-v8a. Android framework bytecode itself is architecture-independent.

## Important terminal limitation
The included terminal is Android's own `/system/bin/sh`, not a full GNU/Linux distribution. It does not bundle Python, Node.js, Git, Bash, or a Linux root filesystem. A true Linux userland requires integrating and packaging a compatible ARM64 userspace (for example a proot-based environment), handling its licenses, storage, process lifecycle, and Android restrictions. This starter deliberately does not claim that those runtimes are already available.

## Current starter features
- Dark mobile editor surface
- Multi-line editing, indentation and line numbers
- Open document using Android document picker
- Terminal command input and output
- Run button placeholder

## Known next steps
- Replace the starter textarea with a bundled offline editor engine such as CodeMirror 6 or Monaco-compatible alternative.
- Implement robust save-as and file-tree workspace using SAF.
- Add language servers, syntax themes, tabs, search/replace, and a real ARM64 Linux environment.
- Add tests and validate on Android 8 / API 26 devices.
