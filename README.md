# FRIS ASIST

FRIS ASIST is an ad-free, native Kotlin floating-tools app for Android. The app is developed independently and does not include Floatee's proprietary source code or assets.

## Branding
- Original blue-and-white FRIS vector mark used for the launcher icon and floating bubble.
- Dedicated monochrome FRIS notification icon.
- Native Android vector assets; no external image download is required.

## Implemented foundation
- Native Kotlin Android project.
- Overlay permission flow and draggable floating bubble.
- Foreground notification while the floating tools are active.
- Adjustable bubble/panel opacity.
- Floating panel with Google Search and a direct Google AI Mode handoff URL.
- Accessibility text reading initiated only when the user taps the read button.
- One-shot OCR fallback using Android MediaProjection consent and Google ML Kit Text Recognition.
- Lens-like area selection on a temporary, user-approved screen capture; only the selected crop is sent to on-device OCR.
- OCR processing is local to the device; the capture service stops after one capture and does not upload or persist the image.
- Floating panel is scrollable, draggable by its header, and resizable in width and height using the bottom handle.
- Android CI workflow added for debug compilation.

## Screen reading behavior and limits
1. Accessibility reading is preferred because it reads exposed UI text without taking a screenshot.
2. If the app does not expose text through Accessibility, the user can choose Scan layar (OCR). Android displays its own screen-capture consent dialog first.
3. Apps that use secure-window protection may show a blank/blocked capture. FRIS ASIST does not bypass secure-window restrictions.
4. OCR accuracy depends on text size, contrast, language, and screen content. Password and editable text fields are excluded from Accessibility reading.

## Still being developed
- Further refinement of region selection/cropping and visual guidance.
- A more robust Google AI Mode handoff and device/region fallback behavior.
- Final motion polish and broad Android-device compatibility checks.
- Launcher icon variants and broad Android-device compatibility checks.
- Complete build, install, and runtime testing across Android versions.

## Build
Open this repository in Android Studio with JDK 17 and Android SDK 35 installed, then sync Gradle and run the app configuration. The GitHub Actions workflow also attempts the app debug build on pushes and pull requests.

This repository is still in development. Do not treat the current source as a release-ready APK until CI and real-device tests pass.


### Build verification

The Android CI workflow compiles the debug variant. Screen capture, OCR, and floating overlay behavior still require on-device testing before release.


## Release verification checklist

- [ ] Android debug build completes in CI.
- [ ] Install and launch on Android 6+ test devices.
- [ ] Verify overlay permission return flow and floating service lifecycle.
- [ ] Verify Accessibility reading and one-shot OCR on-device.
- [ ] Verify region selection, crop coordinates, and local OCR.
- [ ] Verify Google Search and Google AI Mode handoff on supported devices.
- [ ] Check memory, battery use, and cleanup after capture.
