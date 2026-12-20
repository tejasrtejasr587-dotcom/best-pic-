# ATELIER — Morning Report

## Stage 1 + Stage 2 (2026-12-19, latest)

Commits in order:

1. `chore: commit verified Phase 0-4 baseline` — 33-test baseline, verified build outputs
   ignored (also ignores `.kotlin/`).
2. `fix: tonal monochrome harmony, ML Kit cutout timeout/cancellation, dynamic FileProvider` —
   `ColorScience.harmony` now returns `MONOCHROME` for non-neutral hue delta < 15° (light/dark
   tonal pair; `NEUTRAL_PAIR` still checked first, `COMPLEMENTARY` at ≥ 90°), with test
   `tonal_light_dark_pair_is_monochrome`; `MlKitCutoutEngine.cutout` rethrows
   `CancellationException`, catches `TimeoutCancellationException` from an 8 s `withTimeout`
   as fallback; manifest uses `${applicationId}.fileprovider` and the Kotlin call site uses
   `${context.packageName}.fileprovider`. 34 tests, 0 failed.
3. `feat: Live Pose Studio` — Stage 2:
   - dependency `com.google.mlkit:pose-detection:18.0.0-beta5` (bundled 33-keypoint model).
   - pure-JVM `studio/`: `StudioTypes`, `PoseNormalizer` + `StudioGeometry`, `PoseMatcher`,
     `PoseLibrary` (27 templates, gender/mode/vibe/shot aware, top-3 ranking), `LightingAnalyzer`,
     `SceneHarmonyAnalyzer` (uses `ColorScience`), `CompositionAnalyzer`, `PoseCoachEngine`
     (score pose 40 / lighting 25 / scene 20 / framing 15, `CueDebouncer` 1 s hold,
     `AutoShutter` 1 s hold at ≥ 88 then 3-2-1 countdown, resets on dip/motion).
   - Android: `PoseDetectorEngine` (ML Kit stream mode), `YuvSampler` (rotated
     YUV_420_888 → upright 72×96 luma and 48×64 RGB planes), `ui/PoseStudioScreen.kt`
     (CameraX Preview + ImageAnalysis `KEEP_ONLY_LATEST` + ImageCapture, ghost/live overlay,
     grid, filter pills, template carousel with match %, TTS cues + countdown, auto-shutter,
     review with save to `filesDir/lookbook` and FileProvider share), Studio tab in
     `MainActivity`, `lookbook/` added to `file_paths.xml`.
   - tests: `PoseCoachEngineTest` (10) and `SceneAndLightingAnalyzerTest` (9), including the
     pure-pipeline performance gate (< 10 ms/frame, measured average well below 1 ms on JVM).

Verified on the final code with `./gradlew :app:testDebugUnitTest :app:assembleDebug --offline
--rerun-tasks`: BUILD SUCCESSFUL; 53 tests, 0 failures, 0 errors, 0 skipped;
`app/build/outputs/apk/debug/app-debug.apk` rebuilt (about 105 MB, includes the pose model).
Not verified: no emulator/device run, so camera preview, ML Kit runtime inference, TTS and the
ghost alignment on screen have not been visually checked.

## Current state (Phase 0–4 baseline)

- All application sources for Phases 0–4 exist under `app/src/main/kotlin/com/atelier/wardrobe/`
  with four unit test files under `app/src/test/kotlin/com/atelier/wardrobe/`.
- **Verification complete (2026-12-19).**
  - `:app:testDebugUnitTest` — BUILD SUCCESSFUL, 33 tests, 0 failures, 0 errors
    (AdapterContractTest 6, ColorScienceTest 9, StylistEngineTest 12, TaxonomyAndAuthTest 6).
  - `:app:assembleDebug` — BUILD SUCCESSFUL; APK at
    `app/build/outputs/apk/debug/app-debug.apk` (about 21 MB).
- Gradle wrapper for 8.9 is generated (`gradlew`, `gradle/wrapper/`). In the sandbox
  `services.gradle.org` is blocked by the network allowlist, so the wrapper distribution cache
  was seeded from the locally unpacked Gradle 8.9; with that, `./gradlew --no-daemon
  :app:testDebugUnitTest --rerun-tasks` and `./gradlew --no-daemon :app:assembleDebug` both
  succeeded (BUILD SUCCESSFUL, 33 tests, 0 failures).
- `SwipeDeckOverlay.kt` listed in `IMPLEMENTATION_PLAN.md` does not exist as a separate file;
  the AI-ranked card overlay behavior ("Fine-Tune by Scrolling") is implemented inside
  `ui/WardrobeScrollScreen.kt`.

## Fixes made during verification

- `gradle/libs.versions.toml`: ML Kit subject-segmentation coordinate corrected to
  `com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1`.
- `ai/AiAdapters.kt`: `AdapterUnavailableException` is now `open` (it was abstract and thrown
  directly by adapter readiness checks).
- `ai/MlKitCutoutEngine.kt`: use `SubjectSegmentation.getClient(...)` and
  `InputImage.fromBitmap(...)` (both are the real ML Kit APIs).
- `ai/LocalRuleAdapters.kt`: fix Double/Float conversions in the rule-graph embedder.
- `ai/UpgradeAdapters.kt`: fix JSON path (`getJSONArray("choices").getJSONObject(0)...`) and
  throw the typed unavailable exceptions (`TaggerUnavailableException` /
  `TryOnUnavailableException`) for missing consent/key/base URL.
- `ai/PngEncoder.kt`: added the missing PNG encoder used for transparent cutouts.
- `auth/PasswordHasher.kt`: pure-Kotlin Base64 so hashing works in plain JVM unit tests and on
  API 24+ without `android.util.Base64`.
- `data/DemoClosetSeeder.kt`: resolve `Paint.color` through `this.color` so the `color`
  parameter is not reassigned; pass lambdas for earrings instead of an arity-mismatched
  callable reference.
- `data/Entities.kt`: `UserProfileEntity.laneOrder` defaults to `""`; `GarmentEntity.formality`
  defaults to 55.
- `engine/ColorScience.kt`: accept 3-digit and short hex strings; adjusted hue-family bands
  (Yellow 50–100, Blue 200–310) and complementary threshold (Δh ≥ 90°).
- `engine/StylistEngine.kt`: single-lane `CASUAL` pieces match all occasions, zero-timestamp
  wear logs are not "recent", laundry caps the outfit score at 60, two high-chroma
  complementary colors score as a clash, and gap analysis no longer flags thin lanes.
- `ui/`: `Pill` parameter order fixed so trailing-lambda `onClick` works; trailing-lambda
  `PrimaryButton` calls use `onClick =`; added missing imports/helper; removed duplicate
  `Color` import conflict in `StylistDockSheet`; `joinToString` emits `String` ids.
- `AdapterContractTest.kt`: replaced the `java.awt.image.BufferedImage` header check (not
  available in Android JVM unit tests) with direct PNG IHDR byte assertions.

## Environment notes

- `HTTP_PROXY` / `HTTPS_PROXY` = `http://172.19.0.2:3128`, no auth; Java does not read those
  environment variables, so proxy host/port are passed as `-Dhttp.proxyHost` /
  `-Dhttps.proxyHost` / port properties to Gradle.
- Shells run as user `runner` with `HOME=/vercel/sandbox`; the JVM resolves `user.home` to the
  read-only `/home/runner`, so pass `-Duser.home=/vercel/sandbox` and set
  `ANDROID_USER_HOME=/vercel/sandbox/.android`, `GRADLE_USER_HOME=/vercel/sandbox/.gradle`.
- JDK 21 (`/opt/java/jdk`) is on PATH.

## Verified commands

```bash
export ANDROID_HOME="$HOME/Android/Sdk" ANDROID_SDK_ROOT="$HOME/Android/Sdk"
export ANDROID_USER_HOME="$HOME/.android" GRADLE_USER_HOME="$HOME/.gradle"
cd atelier-android
~/tools/gradle-8.9/bin/gradle --no-daemon -Duser.home="$HOME" \
  -Dhttp.proxyHost=172.19.0.2 -Dhttp.proxyPort=3128 \
  -Dhttps.proxyHost=172.19.0.2 -Dhttps.proxyPort=3128 :app:testDebugUnitTest
~/tools/gradle-8.9/bin/gradle --no-daemon -Duser.home="$HOME" \
  -Dhttp.proxyHost=172.19.0.2 -Dhttp.proxyPort=3128 \
  -Dhttps.proxyHost=172.19.0.2 -Dhttps.proxyPort=3128 :app:assembleDebug
```

On a machine with normal internet access, `./gradlew :app:testDebugUnitTest` and
`./gradlew :app:assembleDebug` run the same tasks via the wrapper.
