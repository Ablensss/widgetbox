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
