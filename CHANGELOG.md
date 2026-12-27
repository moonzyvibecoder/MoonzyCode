# MoonzyCode Changelog

All notable changes to MoonzyCode are documented here.

## Unreleased — Android editor and workspace upgrade

### Added
- A native, restricted workspace terminal with real pwd, ls, mkdir, touch, cat, and write operations in the app-private workspace.
- Native terminal output is returned to the editor console.
- Per-file Android document URI tracking for open/save workflows.

### Improved
- Saving a tab now targets the document associated with that filename instead of a single global last-opened URI.
- Save As remembers the selected document for subsequent saves.
- Document display names are read from the Android Storage Access Framework provider.
- Terminal path handling rejects paths that escape the app-private workspace.
- Updated the mobile editor interface to a compact, editor-first dark IDE layout.

### Clarified
- The terminal is not a general-purpose Android/Linux shell.
- The JavaScript runner is not Node.js and does not support npm packages.
- The editor is a lightweight textarea/highlighter, not Monaco or CodeMirror.

## v0.1.17 — 2026-12-26

### Added
- MoonzyCode adaptive Android launcher icon.
- Mobile-first editor interface with touch controls, file tabs, and an in-app file drawer.
- File creation, rename, and delete controls.
- Find/replace, JSON formatting, comment/uncomment, and automatic indentation.
- Basic JavaScript runner, HTML preview, and restricted built-in terminal.

### Notes
- Debug APK for testing; not a Play Store production build.
