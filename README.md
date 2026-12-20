# ATELIER — Offline-first Android Wardrobe

ATELIER is a standalone, offline-first Android wardrobe app built with Kotlin and Jetpack
Compose. It is a separate project from the Framewise web app at the repository root.

- Package / applicationId / namespace: `com.atelier.wardrobe`
- minSdk 24, compileSdk / targetSdk 35
- Stack: Kotlin 2.0.20, AGP 8.5.2, Jetpack Compose (BOM 2024.09.03), Room 2.6.1,
  DataStore, CameraX 1.3.4, Coil 3, ML Kit Subject Segmentation, JUnit 4 + Coroutines Test

## What it does

1. **Onboarding & local auth** — Create Account / Sign In with salted PBKDF2
   (`auth/PasswordHasher.kt`), session kept in DataStore (`auth/SessionStore.kt`), profile and
   lane ordering chosen once.
2. **Wardrobe** — `ui/WardrobeScrollScreen.kt` implements the stacked Cover-Flow
   `HorizontalPager` lanes (Female / Male / Unisex), scale and alpha falloff, center guide,
   haptics, "None" tiles, mode toggles and context chips.
3. **Add a garment** — `ui/AddDressScreen.kt` with `ui/CameraCaptureSheet.kt` (CameraX),
   photo picker, cutout via the active `CutoutEngine`, color extraction and details form.
4. **Stylist** — `engine/StylistEngine.kt` provides rule-based outfit scoring, lock and
   auto-match, gap analysis and trip capsule packing. `ui/StylistDockSheet.kt` shows the
   rationale, Auto-Match, Wear Today, Save Look and share export.
5. **Lookbook & settings** — `ui/LookbookCalendarScreen.kt` tracks wears and cost-per-wear;
   `ui/SettingsScreen.kt` manages profile, AI consent and adapter configuration.
6. **Live Pose Studio** — `ui/PoseStudioScreen.kt` (Studio tab) runs CameraX `ImageAnalysis`
   (`KEEP_ONLY_LATEST`) through bundled ML Kit pose detection (`studio/PoseDetectorEngine.kt`)
   and the pure-JVM `studio/` engine: `PoseNormalizer`, `PoseMatcher`, `PoseLibrary` (27
   curated templates), `LightingAnalyzer`, `SceneHarmonyAnalyzer` (reusing `ColorScience`),
   `CompositionAnalyzer`, and `PoseCoachEngine` (weighted 0–100 score: pose 40 / lighting 25 /
   scene 20 / framing 15, cue hysteresis, 3-2-1 auto-shutter at ≥ 88 for 1.0 s steady hold).
   The overlay draws a translucent ghost skeleton that shifts white → emerald above 85%
   alignment, a live skeleton, selectable grid, filter pills (gender / mode / vibe / shot),
   top-3 template carousel, TTS voice cues, and capture review with save to `filesDir/lookbook`
   and FileProvider share.

## AI adapter tiers

- **Tier 1 (default, fully offline)** — `MlKitCutoutEngine`, `CielabColorTagger`,
  `RuleGraphEmbedder`, `DisabledTryOnEngine` in `ai/`.
- **Tier 2/3 (opt-in, disabled by default)** — `OnnxCutoutEngine` (local `.onnx` model under
  `filesDir/models/`), `NvidiaNimVisionTagger` (OpenAI-compatible endpoint with a user-supplied
  Bearer key), `FashnVton15Engine` (user-configured base URL + Bearer key). Every opt-in
  adapter throws `AdapterUnavailableException` unless `externalAiConsent == true` and the
  required key or model file is present; no keys or responses are bundled or faked.

## Project layout

```
atelier-android/
├── app/src/main/kotlin/com/atelier/wardrobe/
│   ├── ai/            adapter contracts + Tier 1/2/3 implementations
│   ├── auth/          password hashing + session store
│   ├── data/          Room entities, DAOs, database, demo closet seeder
│   ├── engine/        color science + stylist rule engine
│   ├── taxonomy/      wardrobe lanes and categories
│   └── ui/            Compose screens and theme
├── app/src/test/kotlin/com/atelier/wardrobe/   JVM unit tests
└── gradle/libs.versions.toml                   version catalog
```

## Build & test

Requirements: JDK 17+ (JDK 21 verified), Android SDK with `platforms;android-35` and
`build-tools;35.0.0`, and Gradle 8.9 (the wrapper pins 8.9).

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
cd atelier-android
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

If the environment reaches Maven/Google through an HTTP proxy, pass the proxy to the Gradle
JVM, for example:

```bash
./gradlew -Dhttp.proxyHost=<host> -Dhttp.proxyPort=<port> \
          -Dhttps.proxyHost=<host> -Dhttps.proxyPort=<port> :app:testDebugUnitTest
```

## Local toolchain status (cloud sandbox)

Verified on 2026-12-19 with Gradle 8.9 (`~/tools/gradle-8.9`), JDK 21 and Android SDK
platform 35 / build-tools 35.0.0 (`~/Android/Sdk`):

- `./gradlew :app:testDebugUnitTest :app:assembleDebug --rerun-tasks` — BUILD SUCCESSFUL
- 53 unit tests, 0 failed, 0 skipped (AdapterContract 6, ColorScience 10, PoseCoachEngine 10,
  SceneAndLightingAnalyzer 9, StylistEngine 12, TaxonomyAndAuth 6)
- APK at `app/build/outputs/apk/debug/app-debug.apk` (about 105 MB with the bundled
  `com.google.mlkit:pose-detection:18.0.0-beta5` model)

The wrapper (`gradlew`, Gradle 8.9) distribution was seeded from the locally unpacked Gradle
8.9 because `services.gradle.org` is not reachable from the sandbox. See `MORNING_REPORT.md`
for the exact commands and environment notes. The Live Pose Studio has not been exercised on
a physical device or emulator (no camera/ML Kit runtime in the sandbox); its pure-JVM
analyzers and state machines are covered by unit tests.
