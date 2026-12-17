# FrameX

**AI-assisted motion graphics studio for Android.**

FrameX turns a creative brief into a structured, editable motion-scene plan. Gemini acts as the creative planner; the app validates the returned scene data and the native renderer previews it. The app is designed around real operations, local-first projects, and clear separation between model output and rendered media.

## Current implementation

- Native Android app using Kotlin and Jetpack Compose.
- Gemini API key entry and encrypted-at-rest local storage using Android Keystore.
- Live model discovery from the Gemini Models API (only models advertising `generateContent` are offered).
- Background project generation with WorkManager and a foreground notification.
- Structured motion-scene plans, animated preview, local history, delete confirmation, editable scene timings, and local creative skills.
- A GitHub Actions debug-APK build.

## Important scope boundary

The current foundation generates and previews a **motion-scene plan**. It does not yet export a finished MP4, synthesize narration, or provide a full multi-track editor. Those require the video/audio render and timeline phases documented in [PRODUCT_ARCHITECTURE.md](docs/PRODUCT_ARCHITECTURE.md). The UI must not claim those capabilities until the real processing pipeline exists.

## Build

Open this repository in Android Studio, or use the **Android Debug APK** workflow in GitHub Actions. The workflow installs Gradle and Android SDK components on the runner.

- Minimum Android: API 26
- Compile SDK: API 37; target SDK: API 36
- Package: `com.cfstudio.framex`

## Gemini setup

1. Create a Gemini API key in Google AI Studio.
2. Open FrameX → Settings → Gemini API key.
3. Paste the key and save it.
4. Load available models, then select one.
5. Return to Create and submit a motion-graphics brief.

The key is encrypted on the device with Android Keystore and is never written to the repository. This improves protection at rest but does not make a client-side key impossible to extract from a compromised device. Do not share your key or commit it to source control.

## Product principles

- No fake progress, fake model names, mocked exports, or fabricated activity logs.
- Model activity shown in the UI is limited to observable app operations (network request, response received, validation, saving).
- Portrait-first layout with scroll-safe content and custom in-app selection surfaces.
- Motion preview is generated from validated scene data, not a prerecorded sample.
- Projects and user-created skills are stored locally on the device.

See [PRODUCT_ARCHITECTURE.md](docs/PRODUCT_ARCHITECTURE.md) for the product phases and technical design.
