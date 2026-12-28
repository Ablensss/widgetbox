# WidgetBox

Android application for importing ZIP-based interactive mini-app packages, running them in an isolated in-app runtime, editing packages, and exposing lightweight home-screen widgets.

## Platform

- Minimum Android version: Android 11 (API 30)
- Kotlin + Jetpack Compose
- WebView-based HTML/CSS/JavaScript runtime
- Native Android home-screen widgets
- ZIP package import and validation

## Package format

A package is a ZIP archive containing a `widgetbox.json` manifest, an `index.html` entry point, and optional CSS, JavaScript, and assets.

## Security principles

- Reject path traversal and unsafe ZIP entries.
- Enforce extraction size and file-count limits.
- Keep package data isolated per widget.
- Disable network access by default.
- Never execute arbitrary native code.
- Use an isolated WebView origin and a narrow, explicit JavaScript bridge.

## Project status

Initial repository setup. Runtime, package editor, and home-screen widget support are being implemented incrementally.

## Manifest example

```json
{
  "id": "demo-pet",
  "name": "Demo Pet",
  "version": "1.0.0"
}
```

Required files:
- `widgetbox.json`
- `index.html`

Optional files:
- `style.css`
- `script.js`
- `assets/**`

The current importer accepts at most 128 ZIP entries, 32 MiB total extracted data, and 8 MiB per file. Package IDs may contain letters, digits, underscores, and hyphens.

## Current implementation

- ZIP import with canonical-path checks, staging extraction, manifest validation, and size/count limits.
- Isolated WebView origin backed by WebViewAssetLoader; file/content access and non-package requests are blocked.
- Basic HTML/CSS/JavaScript package editor.
- Native home-screen widget that opens the WidgetBox app and displays the first installed package.

The home-screen widget is intentionally a lightweight launcher/status surface. Interactive package execution happens inside the app because Android home-screen widgets do not host a continuous WebView game runtime.
