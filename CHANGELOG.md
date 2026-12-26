# MoonzyCode Changelog

All notable changes to MoonzyCode are documented here.

## Unreleased — Liquid Glass editor upgrade

### Added
- Redesigned the editor with an iOS-inspired Liquid Glass visual system, translucent blurred panels, floating controls, and adaptive layouts.
- Persistent workspace storage using local device storage, so editor files and open tabs survive app restarts.
- HTML live preview in a sandboxed preview frame.
- Editor settings for theme, font size, word wrap, and automatic workspace saving.
- File duplication and language-aware starter snippets.
- Expanded syntax coloring and improved editor status indicators.

### Improved
- Refined file explorer, tabs, console, search/replace, and editor spacing for touch screens.
- Improved auto-indentation and editing shortcuts.
- Added a light theme and a violet glass theme alongside Midnight Glass.

### Notes
- The JavaScript runner remains a basic in-app runner; Python and Kotlin execution are not included.
- The console is intentionally restricted and is not a general-purpose system shell.
- Android document open/save still uses the system file picker.

## v0.1.17 — 2026-12-26

### Added
- Added the MoonzyCode Android launcher icon as an adaptive vector icon.
- Added a mobile-first dark editor interface with larger touch targets and bottom navigation.
- Added file tabs and an in-app file drawer.
- Added file creation, rename, and delete controls.
- Added find/replace, JSON formatting, comment/uncomment, and automatic indentation.
- Added a basic JavaScript run panel and a restricted built-in terminal.

### Improved
- Updated the Android app label and launcher icon references.
- Improved the editor layout for phone-sized screens.

### Notes
- This release is a debug APK for testing, not a Play Store production build.
- Project files are currently held in app memory unless explicitly opened or saved through Android's file picker.
- JavaScript execution is basic; Python and Kotlin execution are not included.
- The built-in terminal is not a general-purpose system shell.
