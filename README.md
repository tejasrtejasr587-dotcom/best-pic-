<div align="center">

# ATELIER

### Offline-First Digital Wardrobe Stylist & Sub-Second Live Pose Studio

**Dress with CIELAB color science. Shoot with real-time on-device computer vision. Zero cloud dependency.**

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Apple%20HIG%20UI-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![CameraX](https://img.shields.io/badge/CameraX-1.3.4-0F9D58?style=for-the-badge&logo=google&logoColor=white)](https://developer.android.com/training/camerax)
[![ML Kit](https://img.shields.io/badge/ML%20Kit-On--Device%20CV-FF6F00?style=for-the-badge&logo=google&logoColor=white)](https://developers.google.com/ml-kit)
[![Architecture](https://img.shields.io/badge/Architecture-100%25%20Offline--First-111111?style=for-the-badge)]()

</div>

---

> **Most styling apps require cloud uploads. Most AI photo coaches take 4+ seconds per frame.**
> **ATELIER** runs both entirely on your phone—pairing a deterministic **CIELAB wardrobe engine** with a **sub-second live pose, lighting, and framing coach** inside a calm, Apple-HIG inspired Android interface.

---

## What Makes ATELIER Different

- **Zero-Cloud Default:** Every garment cutout, color extraction, outfit score, and live camera frame runs locally on-device. No mandatory accounts, no silent uploads, no recurring API bills.
- **Real Color Science, Not Guesswork:** Converts garment and scene pixels from `sRGB` to perceptually uniform **CIELAB** space to compute ΔE distances, tonal monochrome pairings, undertone-to-metal rules, and subject-to-background separation.
- **Sub-Second Live Coaching:** Processes live CameraX frames at **15–30 FPS** with pure-JVM geometry and luminance math (**under 10 ms/frame**) so pose overlays, lighting alerts, and voice cues react instantaneously.
- **Explicit Consent Architecture:** Optional Tier 2 (local ONNX) and Tier 3 (external Vision/VTON) adapters are strictly sealed behind an explicit `externalAiConsent` gate and throw typed exceptions rather than faking output.

---

## Core Modules

### 1. Digital Wardrobe & Deterministic Stylist
Turn a real closet into a searchable, math-backed styling studio:

- **One-Tap Garment Digitization:** Capture via CameraX or gallery picker, remove backgrounds on-device with **ML Kit Subject Segmentation** (with an 8-second timeout and clean original fallback), adjust scale/rotation/brightness/contrast, and export transparent PNGs via a pure-JVM encoder.
- **Perceptual Color & Undertone Engine (`ColorScience.kt`):** Runs K-Means clustering on foreground pixels (`alpha ≥ 128`), classifies **Monochrome** (including tonal light/dark pairs), **Neutral Pair**, **Analogous**, **Complementary**, and **Contrast** harmonies, and calibrates skin undertone from cheek LAB readings.
- **Cover-Flow Mix & Match (`WardrobeScrollScreen`):** Snap garments dead-center across customizable `Female`, `Male`, or `Unisex` taxonomy lanes with haptic detents, lane locking, and a **<30 ms Lock & Auto-Match solver**.
- **Rule-Aware Stylist (`StylistEngine.kt`):** Scores outfits in real time across color harmony, occasion, weather (e.g., flagging suede in rain), undertone-metal matching, max-1-loud-pattern caps, laundry exclusions, and 7-day no-repeat tracking.
- **Closet Intelligence & Lookbooks:** Includes a **38-item Demo Closet Seeder**, monthly wear calendar, cost-per-wear tracker, **Wardrobe Gap Analyzer**, **Trip Capsule Packer**, and crisp **1080×1350 Lookbook PNG** sharing via `FileProvider`.

---

### 2. Live Pose Studio (Sub-Second Photography Coach)
An on-device photography director right inside the viewfinder:

- **Instant Context Selectors:** Tune recommendations without leaving the camera across **Gender**, **8 Shooting Modes** (*Solo Portrait, Couple, Group, Mirror Selfie, Street/Candid, Gym/Fitness, Outfit Showcase, Seated/Cafe*), **8 Vibes** (*Editorial, Casual, Cinematic/Moody, Minimal, Streetwear, Traditional, LinkedIn, Playful*), and **4 Shot Types** (*Headshot, Half-Body, Three-Quarter, Full-Body*).
- **33-Keypoint Pose Matching & Ghost Overlay:** Normalizes live ML Kit pose landmarks relative to torso length and hip midpoint, ranks the **top 3 matching poses** from a curated 24+ template library within 1 second, and projects a translucent **Ghost Pose Overlay** that shifts from **cool white → emerald green** as alignment crosses 85%.
- **Real-Time Directional Lighting Analyzer:** Inspects Y-channel luminance across left cheek, right cheek, forehead, and background to classify *Soft Front, Loop/Rembrandt, Split Side, Harsh Overhead, Backlit Silhouette, Underexposed,* and *Overexposed*—weighted dynamically by your chosen Vibe.
- **Background Harmony & Clutter Guard:** Reuses `ColorScience.kt` to check outfit-to-background CIELAB contrast and measures gradient variance behind the head to flag distracting poles, bright signs, or busy edges.
- **Calm Coaching & Hands-Free Auto-Shutter:** Debounced micro-cues (800–1200 ms hysteresis prevent flickering), optional **Android TTS Voice Coaching**, composition grids (*Rule of Thirds, Golden Ratio, Center*), and an **Auto-Shutter** that triggers after a 1.0-second steady hold at score ≥ 88/100.

| Live Photo Score Component | Weight | What It Evaluates |
| :--- | :---: | :--- |
| **Pose Alignment** | `40%` | Torso-normalized keypoint cosine similarity, shoulder/hip tilt, head yaw, hand placement |
| **Lighting Quality** | `25%` | Directional face/background luminance ratios matched against the active Vibe |
| **Background Harmony & Clutter** | `20%` | Outfit-to-backdrop CIELAB ΔE separation + head-region edge density |
| **Composition & Framing** | `15%` | Eye-line Rule of Thirds alignment, headroom margin, horizon tilt, limb-crop guard |

---

## System Architecture

```mermaid
flowchart LR
    subgraph Camera["CameraX Pipeline (Background Executor)"]
        A[Live YUV_420_888 Frames] --> B[ML Kit Pose Detector\n33 Keypoints]
        A --> C[Y-Channel Luminance\n& Background Sampler]
    end

    subgraph Core["Pure-JVM Deterministic Engines (<10 ms/frame)"]
        B --> D[PoseLibrary & Matcher\nTorso-Normalized Vectors]
        C --> E[LightingAnalyzer\nDirectional Classification]
        C --> F[ColorScience.kt\nsRGB → CIELAB & ΔE]
        B --> G[CompositionAnalyzer\nFraming & Headroom]
        D & E & F & G --> H[PoseCoachEngine\n0–100 Score + Debouncer]
    end

    subgraph Wardrobe["Offline Wardrobe Core"]
        I[Room SQLite + DataStore\nPBKDF2 Local Auth] <--> J[StylistEngine\n<30 ms Auto-Match]
        F <--> J
        K[ML Kit Subject Segmentation\n8s Timeout + Fallback] --> I
    end

    H --> L[Jetpack Compose HUD\nGhost Overlay • Voice TTS • Auto-Shutter]
    J --> M[Cover-Flow Mix & Match\nLookbook 1080×1350 Export]
```

### Privacy & AI Tiering

| Tier | Capabilities | Network Required | Consent Gate |
| :--- | :--- | :---: | :--- |
| **Tier 1 (Default)** | ML Kit Cutout & Pose, CIELAB Color Science, Rule Stylist, Live Pose Studio | **None (100% Offline)** | Always Ready |
| **Tier 2 (Optional Local)** | Custom local ONNX segmentation model (`OnnxCutoutEngine`) | **None (Local File)** | `externalAiConsent` + Model Path |
| **Tier 3 (Optional Cloud)** | NVIDIA NIM Vision Tagger & FASHN VTON 1.5 Virtual Try-On | Opt-in HTTPS | `externalAiConsent` + User API Key |

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & Build** | Kotlin `2.0.20`, AGP `8.5.2`, Gradle `8.9`, KSP |
| **UI & Design System** | Jetpack Compose (BOM `2024.09`), Custom Apple-HIG Alabaster / Obsidian Theme, Tabular Numerals |
| **Camera & Media** | CameraX `1.3.4`, Coil 3, Android `TextToSpeech`, Dynamic `FileProvider` |
| **On-Device ML** | ML Kit Subject Segmentation `16.0.0-beta1`, Bundled ML Kit Pose Detection |
| **Persistence & Security** | Room `2.6.1`, Jetpack DataStore, Salted `PBKDF2WithHmacSHA256` (150,000 iterations) |
| **Testing** | JUnit 4, Kotlinx Coroutines Test, Pure-JVM Engine Suites with Strict Latency Gates |

---

## Project Structure

```text
atelier-android/
└── app/src/
    ├── main/kotlin/com/atelier/wardrobe/
    │   ├── ai/          # Adapter contracts, ML Kit cutout/pose, Tier 2/3 consent-gated engines
    │   ├── data/        # Room entities, DAOs, AtelierDatabase, DataStore session & PBKDF2 auth
    │   ├── engine/      # Pure-JVM core: ColorScience, StylistEngine, PoseLibrary, PoseCoachEngine,
    │   │                # LightingAnalyzer, SceneHarmonyAnalyzer, CompositionAnalyzer
    │   └── ui/          # Apple-HIG Theme, Login/Onboarding, AddDress, Cover-Flow Wardrobe,
    │                    # PoseStudioScreen, LookbookCalendar, Settings
    └── test/kotlin/com/atelier/wardrobe/
        ├── AdapterContractTest.kt
        ├── ColorScienceTest.kt
        ├── PoseCoachEngineTest.kt
        ├── SceneAndLightingAnalyzerTest.kt
        ├── StylistEngineTest.kt
        └── TaxonomyAndAuthTest.kt
```

---

## Getting Started

### Prerequisites
- **JDK 17+**
- **Android SDK** (Platform `35` & matching Build-Tools)
- An Android device (API 26+) or emulator with camera support

### Clone, Test & Build
```bash
git clone [https://github.com/tejasrtejasr587-dotcom/atelier-android.git](https://github.com/tejasrtejasr587-dotcom/atelier-android.git)
cd atelier-android

# Run the full pure-JVM test suite (color science, stylist, auth, pose & lighting engines)
./gradlew :app:testDebugUnitTest --rerun-tasks

# Build the debug APK
./gradlew :app:assembleDebug
```

### Install & Smoke-Test on Device
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk

# Optional: watch runtime logs during first camera & cutout run
adb logcat *:E AndroidRuntime:E
```

---

## Screenshots

> *Add device captures here once installed on hardware:*
> - **Mix & Match Cover-Flow** — Alabaster & Obsidian lanes with live Stylist Score dock
> - **Live Pose Studio** — Ghost Pose Overlay, active Vibe/Mode pills, and real-time score ring
> - **Lookbook Export** — Shareable 1080×1350 card & monthly wear calendar

---

## Engineering Highlights

- **Deterministic Pure-JVM Core:** All color math, styling logic, pose vector matching, lighting classification, debouncing, and auto-shutter state machines live completely outside Android framework classes—making every rule fast, portable, and 100% unit-testable on the JVM.
- **Performance Guardrails:** Automated test gates enforce **<30 ms** full-wardrobe outfit auto-matching and **<10 ms/frame** live pose + scene evaluation.
- **Graceful Hardware Degradation:** Structured concurrency cancellation safety (`CancellationException` rethrow) and explicit ML Kit timeouts ensure the UI never hangs on offline devices or first-run model loads.

---

<div align="center">

Built with precision in **Kotlin + Jetpack Compose** • Local-First by Design

</div>
