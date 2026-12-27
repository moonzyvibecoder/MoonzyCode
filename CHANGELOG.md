# MoonzyCode Changelog

All notable changes to MoonzyCode are documented here.

## Unreleased — Android editor and workspace upgrade

### Added
- A persistent workspace console with real file operations against the editor's own saved files: touch, cat, write, open, and mv.
- Console output is connected to the current editor workspace rather than returning hard-coded file-list examples.

### Improved
- Saving a tab now targets the Android document associated with that filename instead of a single global last-opened URI.
- Save As remembers the selected document for subsequent saves.
- Document display names are read from the Android Storage Access Framework provider.
- Updated the mobile editor interface to a compact, editor-first dark IDE layout.

### Clarified
- The workspace console is not a general-purpose Android/Linux shell.
- The JavaScript runner is not Node.js and does not support npm packages.
- The editor is a lightweight textarea/highlighter, not Monaco or CodeMirror.

## v0.1.17 — 2026-12-26

### Added
- MoonzyCode adaptive Android launcher icon.
- Mobile-first editor interface with touch controls, file tabs, and an in-app file drawer.
- File creation, rename, and delete controls.
- Find/replace, JSON formatting, comment/uncomment, and automatic indentation.
- Basic JavaScript runner, HTML preview, and restricted workspace console.

### Notes
- Debug APK for testing; not a Play Store production build.
