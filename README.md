# MangaLens — Android Floating Speech-Bubble Zoom

A lightweight, 100% on-device Android overlay reader written in **Kotlin** and **Jetpack Compose**. Works on top of Google Chrome (or any manga/manhwa website) with zero downloads, zero uploads, and automatic bitmap recycling.

## Features
- **Floating edge bubble** (`SYSTEM_ALERT_WINDOW`): draggable icon that snaps cleanly to the left or right screen edge.
- **Instant in-memory capture** (`MediaProjection` + `ImageReader`): captures a single screen frame directly in RAM without saving anything to storage.
- **On-device ML Kit OCR**: detects dialogue lines offline (`com.google.mlkit:text-recognition:16.0.1`), groups lines in the same speech bubble using union-find clustering, and sorts in **Right-to-Left, Top-to-Bottom** manga order (or LTR for manhwa).
- **Smooth 250ms zoom overlay**: tap any bubble to zoom and center it, use `Prev` / `Next` buttons or invisible left/right side-tap zones, and tap outside or press **Back to Chrome** to dismiss and immediately call `bitmap.recycle()`.

## How to Get the Installable Android APK

This folder contains the **source code**, not a pre-built `.apk`. You can compile it in two ways:

### Option 1: Free Cloud Build via GitHub (No PC or Android Studio needed)
1. Create a free empty repository on [github.com](https://github.com).
2. Upload all extracted files from this folder (make sure the `.github/workflows/build-apk.yml` file is included).
3. Open the **Actions** tab on your repository—GitHub automatically builds the app in ~3 minutes.
4. Click the completed workflow run, download the **MangaLens-APK** artifact, unzip it once to get `app-debug.apk`, and install it on your Android phone.

### Option 2: Build Locally in Android Studio
1. Open this folder in **Android Studio Ladybug (2024.2+)** or newer.
2. Let Gradle sync with **JDK 17** and Android SDK **35** (minSdk **26** / Android 8.0+).
3. Connect an Android device via USB debugging and press **Run**, or select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Open **MangaLens**, toggle **Overlay Permission**, then toggle **Screen Capture**. Switch back to Chrome and tap the floating edge button on any comic page.

## Notes for Android 14 & 15
- `FloatingOverlayService` declares `foregroundServiceType="mediaProjection"` and registers a `MediaProjection.Callback` before creating the `VirtualDisplay`.
- Each captured `Bitmap` is recycled as soon as the overlay closes so memory footprint stays minimal.
- To support Japanese / Korean / Chinese text scripts as well, add the corresponding ML Kit recognizer artifact (e.g. `text-recognition-japanese:16.0.1`).
