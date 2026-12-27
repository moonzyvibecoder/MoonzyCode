## 1.1.1 - Explorer, Preview, and Lua family

- Added local Ace syntax modes for Lua and Luau, including basic Roblox API-aware highlighting.
- Added Lua and Luau starter snippets.
- Upgraded Explorer with collapsible folder hierarchy, nested workspace paths, and file filtering.
- Added HTML preview refresh and mobile, tablet, and fit-width viewport controls.
- Rust and Go syntax modes remain bundled alongside the existing language modes.

# MoonzyCode Changelog

All notable changes to MoonzyCode are documented here.

## Unreleased — Embedded Ace editor upgrade

### Fixed
- Replaced browser-native confirmation prompts with in-app dialogs so destructive file actions work inside Android WebView.
- Added a visible Close Preview control and global Escape handling for overlays, dialogs, and preview.
- Android Save now reports success or cancellation back to the editor instead of marking a document saved before the storage operation finishes.
- Closing a dirty tab and deleting a workspace file now use an explicit in-app confirmation dialog.

### Added
- Replaced the textarea-based editing surface with the locally bundled Ace editor engine.
- Added language-aware syntax highlighting, line numbers, bracket matching, code folding, autocomplete, and Go to Line.
- Added bundled language modes for TypeScript and Kotlin alongside the existing language set.
- Added HTML/XML/SVG and CSS formatting alongside JSON formatting.
- Bundled the Ace runtime and language assets locally so the editor works offline.

### Improved
- Reworked the interface around a restrained VS Code-like dark palette, compact tabs, a flat activity/navigation surface, and less rounded controls.
- Removed decorative violet/glass theme variants in favor of one consistent dark editor theme.
- Matched Android system bars to the editor surface.
- Kept the mobile editor layout compact and touch-friendly.

## v1.1.0 — Android editor and workspace upgrade

### Added
- A persistent workspace console with real file operations against the editor's own saved files: touch, cat, write, open, and mv.
- Console output is connected to the current editor workspace rather than returning hard-coded file-list examples.

### Improved
- Saving a tab targets the Android document associated with that filename instead of a single global last-opened URI.
- Save As remembers the selected document for subsequent saves.
- Document display names are read from the Android Storage Access Framework provider.
- Updated the mobile editor interface to a compact, editor-first dark IDE layout.

### Clarified
- The workspace console is not a general-purpose Android/Linux shell.
- The JavaScript runner is not Node.js and does not support npm packages.
- The editor uses Ace rather than Monaco or CodeMirror; language-server intelligence is not included.

## v0.1.17 — 2026-12-26

### Added
- MoonzyCode adaptive Android launcher icon.
- Mobile-first editor interface with touch controls, file tabs, and an in-app file drawer.
- File creation, rename, and delete controls.
- Find/replace, JSON formatting, comment/uncomment, and automatic indentation.
- Basic JavaScript runner, HTML preview, and restricted workspace console.

### Notes
- Debug APK for testing; not a Play Store production build.
