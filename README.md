# VoicePad

VoicePad is an offline-first Android voice recorder and transcriber designed for private, on-device speech-to-text powered by adaptive Whisper (`base`, `small`, `large-v3-turbo` int8) via [`sherpa-onnx`](https://github.com/k2-fsa/sherpa-onnx), with an optional Stage 2 on-device transcript cleanup pass powered by `llama.cpp`.

## Core Features & Privacy

- **100% on-device after setup** — Once the speech model files are downloaded during onboarding, all recording, playback, transcription, and optional AI cleanup happen locally with zero cloud audio uploads.
- **Adaptive 3-tier device detection (`DeviceTierDetector`)** — Inspects `ActivityManager.MemoryInfo` (`totalMem`, `availMem`, `isLowRamDevice`), CPU core count, `Build.SOC_MODEL`, and `Build.SUPPORTED_ABIS` at runtime:
  - **Tier 1 — Ultra / Flagship** (`>= 10 GB` RAM, 8+ ARM64 cores, e.g. Dimensity 8400 12 GB): Defaults to `whisper-large-v3-turbo` (int8, 128-mel), `4–6` inference threads, and Stage 2 Cleanup LLM enabled by default (`Qwen2.5-3B-Instruct-Q4_K_M` or `1.5B–1.7B`).
  - **Tier 2 — Mid-Range** (`6–10 GB` RAM): Defaults to `whisper-small` (int8, 80-mel), `4` inference threads, and optional lightweight `1.5B–1.7B Q4_K_M` Cleanup LLM gated by `availMem > 2.5 GB` (unloads Whisper before loading LLM). `large-v3-turbo` remains selectable as a High Accuracy override with a RAM headroom warning badge.
  - **Tier 3 — Entry / Low-RAM** (`< 6 GB` RAM or `isLowRamDevice`): Defaults to `whisper-base` (int8, 80-mel), `2–4` threads, strict sequential chunk release, and hides local Cleanup LLM to avoid `lmkd` OOM kills.
- **Optional Stage 2 Cleanup LLM (Wispr-style formatting)** — Runs downloaded GGUF models locally via prebuilt `llama.cpp` (`n_ctx = 1024`, `n_threads = 4`, `temperature = 0.1`) to fix punctuation, remove fillers (`"um"`, `"uh"`, `"er"`, `"ano"`, `"parang"`, `"kuwan"`), and apply self-corrections while preserving Tagalog, English, and Taglish code-switching verbatim.
- **Configurable audio codecs & bitrates** — Record in **Opus (`.ogg`)**, **AAC (`.m4a`)**, or **MP3 (`.mp3`)** with bitrate presets or custom kbps input (with live estimated MB/hr readout).
- **Live real-time transcription & Taglish switching** — Streams live offline captions during recording from a single `AudioRecord` PCM capture loop, defaulting to Auto-Detect (`""`) with one-tap `Taglish`, `Auto`, `TL`, and `EN` chips (`sherpa-onnx` `language_candidates`).
- **Real-time playback highlighting** — Highlights spoken transcript words in sync with Media3 ExoPlayer playback, shows per-segment language badges, auto-scrolls smoothly, and lets you tap any word to seek.
- **Memory safety & lifecycle handling** — All Whisper and `llama.cpp` inference runs strictly sequentially on a dedicated single-threaded dispatcher (`SpeechInferenceDispatcher`), and `VoicePadApplication.onTrimMemory` / `onLowMemory` releases cached LLM and Whisper weights under memory pressure.
- **Material 3 Expressive & AMOLED Dark UI** — Uses Material 3 Expressive components, Dynamic Color support, optional pure-black (`#000000`) **AMOLED Dark** mode, and bundled SIL-OFL variable fonts (`Plus Jakarta Sans` and `JetBrains Mono`).

## Architecture Overview

Application code lives under `app/src/main/java/com/voicepad/app/`:

| Package | Responsibility |
| --- | --- |
| `audio/` | Foreground `AudioRecord` service (`AudioRecorderService`), multi-codec streaming encoders (Opus `.ogg` with RFC 3533 EOS patcher, AAC-LC `.m4a`, pure-Java LAME MP3 `.mp3`), `AudioChunker`, waveform metering, and Media3 playback. |
| `data/` | Room database, entities, DAOs, repositories, and DataStore preferences (AMOLED dark, codec/bitrate, live captions, nullable ASR tier override, and Stage 2 Cleanup LLM settings). |
| `model/` | `DeviceTierDetector` (3-tier RAM + SoC classifier), `WhisperModelVariant` (`BASE`, `SMALL`, `LARGE_V3_TURBO`), `CleanupLlmModel` (Qwen2.5 3B / Qwen3 1.7B / Qwen2.5 1.5B Q4_K_M), 99+ language + Taglish specs, and WorkManager resumable download workers (`ModelDownloadWorker`, `CleanupModelDownloadWorker`). |
| `speech/` | Dedicated single-threaded `SpeechInferenceDispatcher`, `WhisperEngine` (`sherpa-onnx` 80/128-mel, `language_candidates` code-switching), `TranscriptCleanerEngine` (`llama.cpp` GGUF Wispr-style Taglish formatter), `LiveSpeechSegmenter`, and background `TranscriptionWorker`. |
| `ui/` | Jetpack Compose Material 3 Expressive screens (adaptive onboarding, tier & headroom badges, optional Stage 2 cleanup settings, live captions, word-highlighted reader, and codec/AMOLED settings), navigation, theming, and typography. |
| `util/` | Shared formatting utilities, multi-codec `ExportUtils`, and offline `WordTimingEstimator`. |

## Model Catalog & SHA-256 Verification

All model downloads try the matching GitHub Release asset first (`BuildConfig.VERSION_NAME`) and fall back automatically to Hugging Face with HTTP `Range` resume and exact SHA-256 verification.

### ASR Models (`sherpa-onnx`, int8 ONNX)

| Variant | Repo | Feature Dim | Total Size | Est. RAM | Default Tier |
| --- | --- | ---: | ---: | ---: | --- |
| `whisper-base` | `csukuangfj/sherpa-onnx-whisper-base` | 80-mel | 160.6 MB (`160,609,290` B) | ~250 MB | Tier 3 (Entry / Low-RAM) |
| `whisper-small` | `csukuangfj/sherpa-onnx-whisper-small` | 80-mel | 375.5 MB (`375,485,327` B) | ~650 MB | Tier 2 (Mid-Range) |
| `whisper-large-v3-turbo` | `csukuangfj/sherpa-onnx-whisper-turbo` | 128-mel | 1.04 GB (`1,036,613,791` B) | ~1.85 GB | Tier 1 (Ultra / Flagship) |

#### Whisper Base (int8)

| File | Size (bytes) | SHA-256 |
| --- | ---: | --- |
| `base-encoder.int8.onnx` | `29120534` | `0b8fb1304b6109976038efff5ace81720e00386f3ff6b54ee8c75291ca0a1e11` |
| `base-decoder.int8.onnx` | `130672026` | `9759d217388a01b3a4c7c15533201067b48ae819c4daafc8624e64b9409dc02d` |
| `base-tokens.txt` | `816730` | `b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126` |

#### Whisper Small (int8)

| File | Size (bytes) | SHA-256 |
| --- | ---: | --- |
| `small-encoder.int8.onnx` | `112442483` | `4cbe7b22fa9026b843b60a68640c747de05bafb1a11b57edc0e66c232d9f33a9` |
| `small-decoder.int8.onnx` | `262226114` | `acad50b5c782696e91b55914cc5ab4f756f1532f76e22aa6fc615f39fb69a8ee` |
| `small-tokens.txt` | `816730` | `b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126` |

#### Whisper Large-v3-Turbo (int8)

| File | Size (bytes) | SHA-256 |
| --- | ---: | --- |
| `turbo-encoder.int8.onnx` | `674716297` | `b02dcdf54f348741e93fe732b67d933c8dcb6735655f710640143081db38878b` |
| `turbo-decoder.int8.onnx` | `361080764` | `20accd02388482eb3a46bd615631adfdc85e1eb2c7db9ea3f02a40ffe6b81547` |
| `turbo-tokens.txt` | `816730` | `b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126` |

### Optional Stage 2 Cleanup LLMs (`llama.cpp`, GGUF `Q4_K_M`)

| Model | File | Repo | Size (bytes) | SHA-256 | Eligible Tiers |
| --- | --- | --- | ---: | --- | --- |
| Qwen2.5 3B Instruct | `qwen2.5-3b-instruct-q4_k_m.gguf` | `Qwen/Qwen2.5-3B-Instruct-GGUF` | `2104932768` | `626b4a6678b86442240e33df819e00132d3ba7dddfe1cdc4fbb18e0a9615c62d` | Tier 1 |
| Qwen3 1.7B | `Qwen3-1.7B-Q4_K_M.gguf` | `unsloth/Qwen3-1.7B-GGUF` | `1107409472` | `b139949c5bd74937ad8ed8c8cf3d9ffb1e99c866c823204dc42c0d91fa181897` | Tier 1 & Tier 2 (`availMem > 2.5 GB`) |
| Qwen2.5 1.5B Instruct | `qwen2.5-1.5b-instruct-q4_k_m.gguf` | `Qwen/Qwen2.5-1.5B-Instruct-GGUF` | `1117320736` | `6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e` | Tier 1 & Tier 2 (`availMem > 2.5 GB`) |

## Platform & ABI Support

- **Minimum OS:** Android 10 (API 29)
- **Target / Compile SDK:** `targetSdk 35` / `compileSdk 37.1` (`build-tools 36.0.0`)
- **Toolchain:** AGP `9.3.3` (built-in Kotlin `2.3.21`), Gradle `9.5.0`, KSP `2.3.9`
- **ABI:** `arm64-v8a` only (other ABIs are filtered out via `ndk.abiFilters`)

## Local Build & Test

### Prerequisites

- JDK 21 (bytecode targets JVM 17)
- Android SDK with `platforms;android-37.1` and `build-tools;36.0.0`, configured via `ANDROID_HOME` or `local.properties` (`sdk.dir=/path/to/android-sdk`)

> Gradle automatically downloads and SHA-256-verifies `sherpa-onnx-static-link-onnxruntime-2.0.4.aar`, `jump3r-1.0.5.jar`, and `llama-android-0.1.1.aar` into `app/libs/` (gitignored) before `preBuild`.

### Commands

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Run Android Lint checks
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug

# Build release APK (optional version override)
./gradlew assembleRelease -PvoicepadVersionName=1.0.0
```

## Optional Release Signing

Both local Gradle builds and CI work without a custom release keystore: if signing credentials are omitted, `assembleRelease` falls back to the **debug signing key** so the APK installs directly out-of-the-box.

To sign CI releases with your own keystore, add all four repository secrets in GitHub (**Settings → Secrets and variables → Actions**):

| Secret | Description |
| --- | --- |
| `KEYSTORE_BASE64` | Base64-encoded `.jks` / `.keystore` file contents. |
| `KEY_ALIAS` | Alias of the signing key inside the keystore. |
| `KEYSTORE_PASSWORD` | Password protecting the keystore. |
| `KEY_PASSWORD` | Password protecting the signing key. |

## Automated Releases & Google Colab Fallback

The [Release VoicePad](.github/workflows/release.yml) GitHub Actions workflow runs when pushing a `v*` tag or via manual `workflow_dispatch`. If GitHub Actions runners are queued or unavailable, open [colab/VoicePad_Colab_Release.ipynb](colab/VoicePad_Colab_Release.ipynb) in Google Colab to build, verify, and publish releases directly.
