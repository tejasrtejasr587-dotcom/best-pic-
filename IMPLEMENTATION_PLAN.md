# ATELIER — Implementation Plan

**ATELIER** is an offline-first Android wardrobe stylist: capture garments, browse them as
cover-flow scroll lanes, get rule-based outfit matches, log wears, and track cost-per-wear —
all on-device, with optional opt-in AI adapter tiers.

- Package / applicationId / namespace: `com.atelier.wardrobe`
- minSdk 24, compileSdk / targetSdk 35 (highest available on this machine)
- Stack: Kotlin, Jetpack Compose, Room, DataStore, CameraX, Coil, ML Kit Subject Segmentation
- Accepted locked answers: namespace `com.atelier.wardrobe`; Tier 2/3 adapters throw
  `AdapterUnavailableException` unless `externalAiConsent == true` AND a valid key/path exists;
  Phases 0–5 executed autonomously.

## Phases

### Phase 0 — Gradle Setup, Room DB & Adapter Contracts
Goal: buildable skeleton with database and AI-adapter contracts.
- [x] `gradle/libs.versions.toml` version catalog, wrapper, settings.gradle.kts
- [x] `AndroidManifest.xml` (CAMERA permission, FileProvider)
- [x] Room entities, DAOs, `AtelierDatabase`
- [x] Tier 1–3 adapters: `AiAdapters.kt`, `MlKitCutoutEngine.kt`, `LocalRuleAdapters.kt`, `UpgradeAdapters.kt`
- [x] `AdapterContractTest`
- Acceptance: `AdapterContractTest` passes, project compiles.

### Phase 1 — Local Auth, Onboarding & Adaptive Taxonomy
Goal: sign in / create account, profile-driven taxonomy.
- [x] `PasswordHasher.kt` (salted PBKDF2WithHmacSHA256) + `SessionStore.kt` (DataStore)
- [x] `WardrobeTaxonomy.kt` (Female / Male / Unisex lanes and sub-categories)
- [x] `Theme.kt` (Apple-HIG palette: alabaster / obsidian, frosted glass, focus blue)
- [x] `Components.kt`, `LoginScreen.kt`, `OnboardingScreen.kt`
- [x] `TaxonomyAndAuthTest`
- Acceptance: `TaxonomyAndAuthTest` passes.

### Phase 2 — Dress Detail Studio, ML Kit Cutout & Demo Seeder
Goal: capture and detail-edit garments; seed a demo closet.
- [x] `ColorScience.kt` (K-Means dominant colors, sRGB→CIELAB, ΔE harmony, undertone)
- [x] `DemoClosetSeeder.kt` (Canvas-drawn transparent PNG silhouettes, ≥5 items per major lane)
- [x] `CameraCaptureSheet.kt` (CameraX rear preview + shutter + flash)
- [x] `AddDressScreen.kt` (capture/picker → cutout → adjust → details form → save)
- [x] `ColorScienceTest`
- Acceptance: `ColorScienceTest` passes.

### Phase 3 — Left/Right Horizontal Scroll Selector
Goal: core wardrobe browsing screen.
- [x] `WardrobeScrollScreen.kt` (Cover-Flow `HorizontalPager` lanes, scale/alpha falloff,
      center guide, haptics, None tile, per-lane header, mode toggles, context chips)
- [x] `SwipeDeckOverlay.kt` (AI-ranked cards, "Fine-Tune by Scrolling" → animateScrollToPage)
- Acceptance: clean compile, state wired across lanes / locks / modes.

### Phase 4 — Stylist Engine, Auto-Match Glide, Lookbook & Settings
Goal: the rule-graph stylist and the management screens.
- [x] `StylistEngine.kt` (Live Match Scorer, Lock & Auto-Match, Gap Analyzer, Trip Capsule Packer)
- [x] `StylistDockSheet.kt` (rationale, Auto-Match glide, Wear Today, Save/Share 1080×1350 PNG)
- [x] `LookbookCalendarScreen.kt`, `SettingsScreen.kt`
- [x] `StylistEngineTest`
- Acceptance: `StylistEngineTest` passes.

### Phase 5 — Verification, APK Build & Morning Report
Goal: green tests, debug APK, reports.
- [x] `./gradlew testDebugUnitTest` (100% pass)
- [x] `./gradlew assembleDebug`
- [x] `README.md`, `MORNING_REPORT.md`
- Acceptance: APK exists at `app/build/outputs/apk/debug/app-debug.apk`.

## Risks / assumptions
- No emulator here: instrumented tests and live CameraX preview are not run — verified by unit
  tests + `assembleDebug` only.
- ML Kit segmentation model downloads lazily from Google Play Services on device; the code
  falls back to the original photo when the detector is unavailable.
- Tier 2/3 adapters ship disabled and throw `AdapterUnavailableException` without consent and
  credentials; no keys are bundled.
