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
- OCR processing is local to the device; captures are held temporarily in the app cache for the selected-area flow, are deleted when the selector closes, and are never uploaded by FRIS ASIST.
- Floating panel is scrollable, draggable by its header, and resizable in width and height using the bottom handle.
- Android CI workflow added for debug compilation.

## Screen reading behavior and limits
1. Accessibility reading is preferred because it reads exposed UI text without taking a screenshot.
2. If the app does not expose text through Accessibility, the user can choose Scan layar (OCR). Android displays its own screen-capture consent dialog first.
3. Apps that use secure-window protection may show a blank/blocked capture. FRIS ASIST does not bypass secure-window restrictions.
4. OCR accuracy depends on text size, contrast, language, and screen content. Password and editable text fields are excluded from Accessibility reading.

## Still being developed
- Real-device verification of region selection/cropping and visual guidance.
- A more robust Google AI Mode handoff and device/region fallback behavior.
- Final motion polish and broad Android-device compatibility checks.
- Launcher icon polish and broad Android-device compatibility checks.
- Complete build, install, and runtime testing across Android versions.

## Build
Open this repository in Android Studio with JDK 17 and Android SDK 35 installed, then sync Gradle and run the app configuration. The GitHub Actions workflow runs Android lint, unit-test tasks, and the debug APK build on pushes and pull requests.

This repository is still in development. Do not treat the current source as a release-ready APK until CI and real-device tests pass.


### Build verification

The Android CI workflow checks lint, unit-test tasks, and debug compilation. Screen capture, OCR, and floating overlay behavior still require on-device testing before release. Region selection is launched from the still-visible consent Activity after the one-shot capture is ready, avoiding a background Activity launch.


## Device test checklist

- [ ] Grant and revoke overlay permission; confirm the bubble starts only after permission is granted.
- [ ] Drag the bubble and open/close the floating panel repeatedly.
- [ ] Resize the panel and test the opacity slider from 0% to 100%.
- [ ] Enable Accessibility and read text from apps that expose an accessibility tree.
- [ ] Run one-shot OCR after approving Android's capture dialog.
- [ ] Select an area and confirm only the selected crop is processed locally.
- [ ] Confirm cancellation or system interruption returns a clear message instead of leaving a waiting screen.
- [ ] Verify Google Search and Google AI handoff on the target device.
- [ ] Check battery, memory, and service cleanup after each scan.
