# FRIS ASIST

FRIS ASIST is an ad-free, native Kotlin floating assistant for Android. It is an independent implementation and does not include Floatee's proprietary source code or assets.

## Features in this build

- Native Android app with an original FRIS blue-and-white vector icon.
- Draggable floating bubble and floating panel.
- Adjustable opacity for the bubble and panel.
- Floating panel can be moved and resized.
- Google Search handoff.
- Direct handoff to Google Search's AI Mode entry point.
- User-initiated screen text reading through Android Accessibility Service.
- Password and editable text fields are excluded from screen reading.
- No ads SDK, analytics SDK, or MediaProjection permission. OCR uses Android Accessibility screenshot capability on Android 11+ and on-device ML Kit.

## Screen reading and privacy

1. Enable **FRIS ASIST** in Android Settings → Accessibility.
2. Open the floating panel while viewing the app/page you want to read.
3. Tap **Baca layar (Accessibility)** to read text exposed by the visible app's Android Accessibility tree.
4. If text is embedded in images or custom-drawn content, tap **Scan OCR layar**. Android 11+ uses the screenshot capability of the already-enabled Accessibility service; there is no separate MediaProjection consent dialog.
4. The text remains in the panel unless you explicitly tap a Google Search or Google AI action. Those actions send the selected text to Google through the browser.

The Accessibility service ignores accessibility event contents. Both tree reading and OCR start only after an explicit button tap. OCR is processed on-device with ML Kit. Images and recognized text are not saved to app storage or sent to FRIS servers.

**Important limitations:** Accessibility may expose little text from games, canvas-based interfaces, or custom-rendered content; OCR can help when visual text is present. Android 11+ is required for the no-extra-consent OCR path. Android 6–10 still support Accessibility text reading but not this OCR capture method. Secure-window protections are respected.

## Permissions

- Display over other apps: required for the floating bubble and panel.
- Foreground service: keeps the user-enabled floating panel running.
- Notifications: used for the foreground-service notification on supported Android versions.
- Accessibility: optional; required only for the screen-reading feature.

The app targets Android 6.0 (API 23) and newer. Actual behavior can vary by Android version and device vendor.

## Build and test

Open the project in Android Studio with JDK 17 and Android SDK 35 installed. The GitHub Actions workflow runs Android lint, unit-test tasks, and a debug APK build. On successful builds it uploads the APK as a workflow artifact named **FRIS-ASIST-debug-apk**.

Before treating this as a release, install and test the APK on real devices. In particular, verify overlay permission, Accessibility activation, screen reading across several apps, Google handoff, and service behavior after reboot or app force-stop. A successful CI build does not replace device testing.
