# FRIS ASIST

Floating assistant Android app, built independently. No advertising SDK is included.

## Compatibility
- Minimum Android: 6.0 (API 23), selected for the planned ML Kit OCR dependency.
- Designed to adapt to supported Android versions and device form factors.
- Features requiring newer platform APIs will be gated at runtime.
- Android vendors may apply additional background-service and overlay restrictions.

## Current foundation
- Native Kotlin Android project.
- Overlay permission flow.
- User-controlled floating bubble with drag movement.
- Foreground notification while the panel is active.
- Panel opacity setting.
- Accessibility service declaration reserved for explicit user-initiated actions.

## Planned
- User-triggered screen capture with Android MediaProjection consent.
- OCR with Google ML Kit.
- Search selected text with Google.
- Send selected text or an image to a user-selected AI destination.
- Selectable screen region and movable/resizable result panel.
- Clipboard actions and quick tools.

## Build
Open this repository in Android Studio with JDK 17 and Android SDK 35 installed, then sync Gradle and run the `:app` configuration.

This is an initial source scaffold, not a release APK. Device testing and completion of the planned scan flows are still required.
