<div align="center">

# ATELIER

**Offline-First Android Wardrobe Stylist & Real-Time Live Pose Studio**

[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024--35)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.09.03-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Tests](https://img.shields.io/badge/Unit%20Tests-78%2F78%20Passing-2EA043?style=flat-square)](#verification--test-suite)
[![Android Lint](https://img.shields.io/badge/Lint-0%20Errors-2EA043?style=flat-square)](#verification--test-suite)
[![Privacy](https://img.shields.io/badge/Architecture-100%25%20Offline--First-111827?style=flat-square)](#privacy--security-model)

*Organize your closet, score outfits with deterministic CIELAB color science, track cost-per-wear, and direct every shot with an on-device real-time Pose Coach—zero cloud accounts, zero telemetry, zero required API keys.*

</div>

---

## Table of Contents

- [Overview & Design Philosophy](#overview--design-philosophy)
- [Core Features](#core-features)
  - [1. Local Auth, Onboarding & Demo Closet](#1-local-auth-onboarding--demo-closet)
  - [2. Cover-Flow Mix & Match Wardrobe](#2-cover-flow-mix--match-wardrobe)
  - [3. Smart Garment Capture & Background Cutout](#3-smart-garment-capture--background-cutout)
  - [4. Color Science & Deterministic Stylist Engine](#4-color-science--deterministic-stylist-engine)
  - [5. Lookbook Calendar & Cost-Per-Wear Analytics](#5-lookbook-calendar--cost-per-wear-analytics)
  - [6. Live Pose Studio (Real-Time Camera Coach)](#6-live-pose-studio-real-time-camera-coach)
- [System Architecture](#system-architecture)
- [Three-Tier AI Adapter System](#three-tier-ai-adapter-system)
- [Privacy & Security Model](#privacy--security-model)
- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [Build, Test & Install](#build-test--install)
- [Verification & Test Suite](#verification--test-suite)

---

## Overview & Design Philosophy

Most wardrobe and photography apps lock core functionality behind cloud uploads, recurring subscriptions, or opaque remote inference. **ATELIER** (`com.atelier.wardrobe`) is engineered as a standalone, native Android application built on four principles:

1. **Offline-First by Default:** Authentication, Room persistence, CIELAB color analysis, outfit scoring, pose detection, lighting evaluation, and lookbook rendering all run locally on-device.
2. **Fail-Closed External AI:** Optional Tier 2 (local ONNX) and Tier 3 (remote vision/VTON APIs) adapters are strictly disabled out of the box and throw `AdapterUnavailableException` unless the user explicitly enables `externalAiConsent` and supplies their own model file or API credentials.
3. **Pure-JVM Core Engines:** Color math, wardrobe styling, pose normalization, lighting/scene harmony scoring, and YUV rotation logic are isolated from Android framework classes so they remain fast, deterministic, and thoroughly unit-tested on the JVM.
4. **Main-Thread Discipline:** Heavy image encoding, ML Kit segmentation, CameraX frame sampling, demo closet seeding, and `1080×1350` Lookbook PNG rendering run off the Main thread (`Dispatchers.IO` / `Dispatchers.Default`) to keep Compose animations and camera previews fluid.

---

## Core Features

### 1. Local Auth, Onboarding & Demo Closet
- **Salted PBKDF2 Authentication:** Account creation and sign-in hash credentials locally using `PasswordHasher.kt` and verify strictly against persisted profiles via `SignInVerifier.kt` (rejecting unknown emails or mismatched hashes with inline feedback).
- **Persistent Sessions:** Active session state is stored in Jetpack DataStore (`SessionStore.kt`).
- **One-Time Onboarding:** Users select their wardrobe presentation (**Female / Male / Unisex**) and preferred lane ordering once.
- **Instant Demo Closet (`DemoClosetSeeder.kt`):** Generates an idempotent 36-garment starter wardrobe (5+ items per core lane) with transparent 512×512 PNG assets on `Dispatchers.IO` so the full app can be explored immediately without taking photos first.

### 2. Cover-Flow Mix & Match Wardrobe
- **Stacked Cover-Flow Lanes (`WardrobeScrollScreen.kt`):** Multi-lane `HorizontalPager` carousel with smooth scale and alpha falloff, subtle center alignment guides, tactile haptics, and explicit **"None"** tiles for optional layers.
- **Dynamic Context & Modes:** Toggle wardrobe presentation, lock individual lanes to anchor a favorite piece, and switch occasion/weather context chips to dynamically re-evaluate outfit compatibility.

### 3. Smart Garment Capture & Background Cutout
- **Dual Capture Flow (`AddDressScreen.kt` & `CameraCaptureSheet.kt`):** Capture garments directly through CameraX or import safely from the Android photo picker (`PhotoImport.kt`, with guaranteed `cache/capture` directory creation and null-stream handling).
- **On-Device Subject Segmentation (`MlKitCutoutEngine.kt`):** Removes garment backgrounds via ML Kit Subject Segmentation with an enforced **8-second timeout** (`TimeoutCancellationException`) that gracefully falls back to the original photo with a before/after toggle if Play Services is offline or unavailable.
- **Automated Color Tagging:** Extracts dominant garment color profiles in CIELAB space (`CielabColorTagger`) to pre-fill styling metadata.

### 4. Color Science & Deterministic Stylist Engine
- **Perceptual Color Math (`ColorScience.kt`):** Evaluates color harmony, contrast, and neutral balance using CIELAB perceptual distance rather than naive RGB comparisons.
- **Rule-Based Styling (`StylistEngine.kt` & `WardrobeStylist.kt`):**
  - **Live Outfit Scoring:** Continuously scores the currently centered combination across lanes and surfaces human-readable styling rationale in `StylistDockSheet.kt`.
  - **Lock-Aware Auto-Match:** Respects locked lanes and snaps unlocked pagers to the highest-scoring outfit combination.
  - **Ranked Swipe Deck:** Generates ranked outfit cards with **Next Look** browsing and one-tap **Fine-Tune** back into Mix & Match.
  - **Wardrobe Intelligence:** Built-in closet gap analysis and trip capsule packing recommendations.
- **Shareable Lookbook Export:** Renders high-resolution `1080×1350` Lookbook PNG cards off the Main thread and shares them securely through `FileProvider`.

### 5. Lookbook Calendar & Cost-Per-Wear Analytics
- **Reactive Room Persistence (`Daos.kt` & `LookbookCalendarScreen.kt`):** Driven by live Kotlin `Flow` queries for garments, saved looks, wear logs, and profiles.
- **Wear Tracking:** Logging **Wear Today** or **Save Look** immediately updates calendar history, outfit reuse frequency, and per-garment cost-per-wear metrics.

### 6. Live Pose Studio (Real-Time Camera Coach)
Built inside `PoseStudioScreen.kt` and the `studio/` package, the **Studio** tab turns CameraX into an interactive real-time photo director:

- **Live Analysis Pipeline:** CameraX `ImageAnalysis` (`STRATEGY_KEEP_ONLY_LATEST`, `YUV_420_888`) processes frames on background executors with strict `ImageProxy.close()` guarantees across every success, error, and cancellation path.
- **Bundled ML Kit Pose Detection (`PoseDetectorEngine.kt`):** Runs on-device body landmark detection in real time without network downloads.
- **Sensor-Accurate YUV Sampling (`YuvSampler.kt`):** Correctly maps `0°`, `90°`, `180°`, and `270°` sensor orientations (including portrait front cameras) for accurate lighting and scene telemetry.
- **27 Curated Pose Templates (`PoseLibrary.kt`):** Filterable by **Gender**, **Mode**, **Vibe**, and **Shot Type**, complete with a live top-3 recommended template carousel.
- **Weighted 0–100 Composite Coaching Score (`PoseCoachEngine.kt`):**

  | Signal | Weight | Analyzer | What It Evaluates |
  |---|---:|---|---|
  | **Pose Alignment** | **40%** | `PoseNormalizer` + `PoseMatcher` | Scale/translation-normalized joint geometry vs. target template |
  | **Lighting Quality** | **25%** | `LightingAnalyzer` | Subject luminance, dynamic range, backlight/shadow balance |
  | **Scene Harmony** | **20%** | `SceneHarmonyAnalyzer` | Outfit-to-background perceptual harmony (reuses `ColorScience`) |
  | **Framing & Composition** | **15%** | `CompositionAnalyzer` | Headroom, subject centering/rule-of-thirds, edge clipping |

- **Visual & Audio Guidance:**
  - Translucent **Ghost Skeleton Overlay** that transitions smoothly from **white → emerald** once pose alignment exceeds **85%**.
  - Live skeleton tracking, selectable composition grid overlay, and front/rear lens switching.
  - **Voice Coaching (TTS)** with cue hysteresis to prevent rapid audio flicker, cleanly shut down on screen disposal.
  - **3-2-1 Auto-Shutter:** Automatically counts down and captures when the composite score holds **≥ 88 for 1.0 second**, with instant review, local save (`filesDir/lookbook`), and `FileProvider` sharing.

---

## System Architecture

```mermaid
flowchart TB
    subgraph UI["Jetpack Compose UI Layer (ui/)"]
        AUTH_UI["Login & Onboarding"]
        WARDROBE_UI["Cover-Flow Wardrobe & Swipe Deck"]
        ADD_UI["Add Dress & Camera Capture"]
        DOCK_UI["Stylist Dock & Lookbook Calendar"]
        STUDIO_UI["Live Pose Studio & Ghost Overlay"]
        SETTINGS_UI["Settings & AI Consent"]
    end

    subgraph ENGINES["Pure-JVM Core Engines (engine/ & studio/)"]
        COLOR["ColorScience (CIELAB)"]
        STYLIST["StylistEngine & WardrobeStylist"]
        POSE["PoseNormalizer / PoseMatcher / PoseLibrary"]
        SCENE["Lighting / SceneHarmony / Composition"]
        COACH["PoseCoachEngine (40/25/20/15 + Hysteresis)"]
    end

    subgraph PLATFORM["On-Device Android & AI Layer (ai/ & auth/)"]
        CAMX["CameraX (Preview, ImageAnalysis, ImageCapture)"]
        MLPOSE["Bundled ML Kit Pose Detection"]
        RESOLVER["CutoutEngineResolver"]
        TIER1["Tier 1 Offline (ML Kit Cutout / CIELAB / Rules)"]
        TIER23["Tier 2/3 Opt-In (ONNX / NVIDIA NIM / FASHN)"]
        CRYPTO["PBKDF2 PasswordHasher & SignInVerifier"]
    end

    subgraph STORAGE["Local Persistence (data/)"]
        ROOM[("Room SQLite DB\n(Profiles, Garments, Looks, WearLog)")]
        DS[("DataStore\n(Session State)")]
        FILES["App-Private Storage + FileProvider\n(shared/, lookbook/, models/, capture/)"]
    end

    AUTH_UI --> CRYPTO --> ROOM
    AUTH_UI --> DS
    WARDROBE_UI --> STYLIST --> COLOR
    WARDROBE_UI --> ROOM
    DOCK_UI --> STYLIST
    DOCK_UI --> ROOM
    DOCK_UI --> FILES
    ADD_UI --> RESOLVER
    SETTINGS_UI -.->|AdapterConfig + Consent| RESOLVER
    RESOLVER --> TIER1
    RESOLVER -.->|Opt-In Only| TIER23
    STUDIO_UI --> CAMX --> MLPOSE --> POSE --> COACH
    CAMX -->|YuvSampler| SCENE --> COACH
    SCENE --> COLOR
    STUDIO_UI --> FILES
```

---

## Three-Tier AI Adapter System

ATELIER cleanly decouples vision and styling features behind Kotlin interfaces (`AiAdapters.kt`) resolved dynamically through `CutoutEngineResolver.kt`:

| Tier | Mode | Components | Requirement |
|---|---|---|---|
| **Tier 1** *(Default)* | **100% Offline** | `MlKitCutoutEngine`, `CielabColorTagger`, `RuleGraphEmbedder`, `DisabledTryOnEngine` | Works out of the box—no keys or external setup |
| **Tier 2** *(Opt-In)* | **Local Custom Model** | `OnnxCutoutEngine` | `externalAiConsent == true` + user-provided `.onnx` file in `filesDir/models/` |
| **Tier 3** *(Opt-In)* | **BYOK Remote API** | `NvidiaNimVisionTagger`, `FashnVton15Engine` | `externalAiConsent == true` + user-supplied endpoint URL & Bearer key |

> **Strict Guardrail:** No API keys, endpoints, or mocked responses are bundled. If a Tier 2/3 adapter is selected without explicit consent or a valid local model/key, it fails closed with `AdapterUnavailableException` or falls back cleanly to Tier 1.

---

## Privacy & Security Model

- **Zero Cloud Sync:** Room databases and garment PNGs remain inside app-private storage.
- **Auto-Backup Disabled:** `android:allowBackup="false"` paired with `res/xml/data_extraction_rules.xml` prevents local password hashes, salts, profiles, and closet photos from being uploaded to Android cloud backups or device transfers.
- **Scoped File Sharing:** Only explicit share exports are exposed via `${applicationId}.fileprovider` (`res/xml/file_paths.xml` covering `shared/`, `models/`, `capture/`, and `lookbook/`).
- **Minimal Permissions:** Requests only `android.permission.CAMERA` at runtime (with graceful denial fallback UI). Photo picking works without camera permission.

---

## Tech Stack

| Category | Technologies |
|---|---|
| **Language & Build** | Kotlin `2.0.20`, Android Gradle Plugin `8.5.2`, Gradle `8.9`, JDK 17+ (JDK 21 verified) |
| **Android SDK** | `minSdk 24` (Android 7.0), `compileSdk 35`, `targetSdk 35` |
| **UI & Imaging** | Jetpack Compose (BOM `2024.09.03`), Material 3, Coil 3 |
| **Persistence** | Room `2.6.1` (KSP + reactive `Flow` DAOs), Jetpack DataStore |
| **Camera & On-Device ML** | CameraX `1.3.4`, ML Kit Pose Detection `18.0.0-beta5` (bundled), ML Kit Subject Segmentation `16.0.0-beta1` |
| **Testing** | JUnit 4, Kotlinx Coroutines Test, pure-JVM unit suites |

---

## Project Structure

```text
atelier-android/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── kotlin/com/atelier/wardrobe/
│       │   │   ├── AtelierApp.kt
│       │   │   ├── MainActivity.kt
│       │   │   ├── ai/          # Adapter contracts, CutoutEngineResolver, Tier 1/2/3 engines, PngEncoder
│       │   │   ├── auth/        # PasswordHasher (PBKDF2), SignInVerifier, SessionStore
│       │   │   ├── data/        # AtelierDatabase, Entities, Flow Daos, DemoClosetSeeder
│       │   │   ├── engine/      # ColorScience (CIELAB), StylistEngine, WardrobeStylist
│       │   │   ├── studio/      # PoseDetectorEngine, PoseCoachEngine, PoseLibrary (27),
│       │   │   │                # PoseNormalizer, PoseMatcher, Lighting/Scene/Composition analyzers, YuvSampler
│       │   │   ├── taxonomy/    # Female / Male / Unisex lanes & garment categories
│       │   │   └── ui/          # Compose screens, CameraCaptureSheet, PhotoImport, Theme & Components
│       │   └── res/
│       │       └── xml/         # file_paths.xml (FileProvider), data_extraction_rules.xml
│       └── test/kotlin/com/atelier/wardrobe/
│           ├── AdapterContractTest.kt
│           ├── AuthAndImportTest.kt
│           ├── ColorScienceTest.kt
│           ├── CutoutEngineResolverTest.kt
│           ├── PoseCoachEngineTest.kt
│           ├── SceneAndLightingAnalyzerTest.kt
│           ├── StylistEngineTest.kt
│           ├── TaxonomyAndAuthTest.kt
│           ├── WardrobeStylistTest.kt
│           └── YuvRotationTest.kt
├── gradle/libs.versions.toml    # Centralized Gradle version catalog
├── build.gradle.kts
└── settings.gradle.kts
```

---

## Build, Test & Install

### Prerequisites
- **JDK 17+** (verified with JDK 21)
- **Android SDK** with `platforms;android-35` and `build-tools;35.0.0`
- **Gradle 8.9** (managed automatically via `./gradlew` / `.\gradlew.bat`)

### Run Unit Tests, Lint & Build Debug APK

**Linux / macOS:**
```bash
export ANDROID_HOME="$HOME/Android/Sdk"
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

**Windows (PowerShell):**
```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

**Optional HTTP Proxy Flags** *(if building behind a corporate/campus proxy):*
```bash
./gradlew -Dhttp.proxyHost=<host> -Dhttp.proxyPort=<port> \
          -Dhttps.proxyHost=<host> -Dhttps.proxyPort=<port> :app:testDebugUnitTest
```

The compiled debug APK (~105 MB, including the bundled ML Kit pose model) is written to:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Install on an Android Device
- **Via ADB:**
  ```bash
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```
- **Direct Sideload:** Copy `app-debug.apk` to your phone's `Downloads` folder, tap it in your Files app, allow installing from that source, and open **ATELIER**.

---

## Verification & Test Suite

Verified with `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug --rerun-tasks`:

- **Build Status:** `BUILD SUCCESSFUL`
- **Unit Tests:** **78 / 78 passing** across **10 test suites** (0 failed, 0 skipped, 0 `@Ignore`)
- **Android Lint:** **0 errors**
- **APK Output:** `app/build/outputs/apk/debug/app-debug.apk` (~105 MB; excluded from Git via `.gitignore`)

| Test Suite | Scope Covered |
|---|---|
| `AdapterContractTest` | Tier 1/2/3 consent enforcement and `AdapterUnavailableException` contracts |
| `AuthAndImportTest` | Strict sign-in verification (rejecting unknown emails/wrong passwords) & null-safe photo import |
| `ColorScienceTest` | CIELAB conversions, perceptual delta-E, neutral/harmony scoring |
| `CutoutEngineResolverTest` | Tier 1 vs. Tier 2 model-file + consent resolution logic |
| `PoseCoachEngineTest` | Weighted 0–100 score aggregation, cue hysteresis, 1.0 s ≥ 88 auto-shutter state machine |
| `SceneAndLightingAnalyzerTest` | Luminance, exposure balance, background harmony, and composition checks |
| `StylistEngineTest` | Outfit scoring, lock-aware matching, gap analysis, and trip capsule packing |
| `TaxonomyAndAuthTest` | Lane/category taxonomy rules and PBKDF2 password hashing |
| `WardrobeStylistTest` | Live center-selection matching, Auto-Match lane snapping, and Swipe Deck ranking |
| `YuvRotationTest` | Sensor-to-upright coordinate transforms across `0°`, `90°`, `180°`, and `270°` rotations |

> **Hardware Note:** CameraX capture, front/rear preview mirroring, ML Kit runtime inference, and Android share intents are compile- and unit-verified; run a quick on-device pass on physical Android hardware after building to validate device-specific camera sensors.
