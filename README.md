# VoicePad

VoicePad is an offline-first Android voice recorder and transcriber designed for private, on-device speech-to-text powered by adaptive Whisper (`base`, `small`, `large-v3-turbo` int8) via [`sherpa-onnx`](https://github.com/k2-fsa/sherpa-onnx).

## Core Features & Privacy

- **100% on-device after setup** — Once the Whisper model files are downloaded during onboarding, all recording, playback, and post-recording transcription happen locally with zero cloud audio uploads.
- **Instant-record morphing mini-recorder popup** — Tapping **Record** in the Library immediately starts recording and smoothly expands the button into a compact floating screen-recorder-style popup (live timer, codec/size pill, reactive waveform, quick `Auto` / `Taglish` / `TL` / `EN` chips, Discard, Pause/Resume, Done, and an Expand button to open the full-screen waveform studio).
- **Compact Material 3 Expressive Library & multi-select** — Date-grouped connected expressive cards (`TODAY`, `YESTERDAY`, `EARLIER`) with crisp single-line previews and no redundant `"Ready"` badge clutter. Long-press any note (or tap `⋯` → **Select**) to rename, share single or multiple audio files, or bulk-delete recordings and their local files.
- **Adaptive 3-tier device detection (`DeviceTierDetector`)** — Inspects `ActivityManager.MemoryInfo` (`totalMem`, `availMem`, `isLowRamDevice`), CPU core count, `Build.SOC_MODEL`, and `Build.SUPPORTED_ABIS` at runtime:
  - **Tier 1 — Ultra / Flagship** (`>= 10 GB` RAM, 8+ ARM64 cores, e.g. Dimensity 8400 12 GB): Defaults to `whisper-large-v3-turbo` (int8, 128-mel), `4–6` inference threads.
  - **Tier 2 — Mid-Range** (`6–10 GB` RAM): Defaults to `whisper-small` (int8, 80-mel), `4` inference threads (`large-v3-turbo` remains selectable in Settings with a RAM headroom warning badge).
  - **Tier 3 — Entry / Low-RAM** (`< 6 GB` RAM or `isLowRamDevice`): Defaults to `whisper-base` (int8, 80-mel), `2–4` threads, and strict sequential chunk release.
- **Configurable audio codecs & bitrates** — Record in **Opus (`.ogg`)**, **AAC (`.m4a`)**, or **MP3 (`.mp3`)** with bitrate presets or custom kbps input (with live estimated MB/hr readout).
- **Post-recording utterance transcription & Taglish switching** — Defaults to Auto-Detect (`""`) with one-tap `Auto`, `Taglish`, `TL`, and `EN` chips (`sherpa-onnx` `language_candidates`) so natural Tagalog + English code-switching transcribes cleanly per utterance.
- **Real-time playback highlighting** — Highlights spoken transcript words in sync with Media3 ExoPlayer playback, shows per-segment language badges, auto-scrolls smoothly, and lets you tap any word to seek.
- **Memory safety & single-threaded inference** — All Whisper decoding runs sequentially on `SpeechInferenceDispatcher`, and `VoicePadApplication.onTrimMemory` / `onLowMemory` releases cached model weights under memory pressure.
- **Material 3 Expressive & AMOLED Dark UI** — Dynamic Color support, optional pure-black (`#000000`) **AMOLED Dark** mode, and bundled SIL-OFL variable fonts (`Plus Jakarta Sans` and `JetBrains Mono`).

## Architecture Overview

Application code lives under `app/src/main/java/com/voicepad/app/`:

| Package | Responsibility |
| --- | --- |
| `audio/` | Foreground `AudioRecord` service (`AudioRecorderService`), multi-codec streaming encoders (Opus `.ogg` with RFC 3533 EOS patcher, AAC-LC `.m4a`, pure-Java LAME MP3 `.mp3`), `RecordingSaveCoordinator`, `AudioChunker`, waveform metering, and Media3 playback. |
| `data/` | Room database, entities, DAOs, repositories, and DataStore preferences (AMOLED dark, codec/bitrate, default language/task, and nullable ASR tier override). |
| `model/` | `DeviceTierDetector` (3-tier RAM + SoC classifier), `WhisperModelVariant` (`BASE`, `SMALL`, `LARGE_V3_TURBO`), 99+ language + Taglish specs, and resumable WorkManager download worker (`ModelDownloadWorker`). |
| `speech/` | Dedicated single-threaded `SpeechInferenceDispatcher`, `WhisperEngine` (`sherpa-onnx` 80/128-mel, `language_candidates` code-switching), and background `TranscriptionWorker`. |
| `ui/` | Jetpack Compose Material 3 Expressive screens (date-grouped Library with selection mode & `MorphingMiniRecorder`, clean full-screen `RecorderScreen`, word-highlighted `DetailScreen`, adaptive `OnboardingScreen`, and `SettingsScreen`). |
| `util/` | Shared formatting utilities, single/multi-file `ExportUtils`, and offline `WordTimingEstimator`. |

## Whisper Model Catalog & SHA-256 Verification

All model downloads try the matching GitHub Release asset first (`BuildConfig.VERSION_NAME`) and fall back automatically to Hugging Face with HTTP `Range` resume and exact SHA-256 verification.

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

## Platform & ABI Support

- **Minimum OS:** Android 10 (API 29)
- **Target / Compile SDK:** `targetSdk 35` / `compileSdk 37.1` (`build-tools 36.0.0`)
- **Toolchain:** AGP `9.3.3` (built-in Kotlin `2.3.21`), Gradle `9.5.0`, KSP `2.3.9`
- **ABI:** `arm64-v8a` only (other ABIs are filtered out via `ndk.abiFilters`)

## Local Build & Test

> Gradle automatically downloads and SHA-256-verifies `sherpa-onnx-static-link-onnxruntime-2.0.4.aar` and `jump3r-1.0.5.jar` into `app/libs/` (gitignored) before `preBuild`.

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
./gradlew assembleRelease -PvoicepadVersionName=1.2.0
```

## Optional Release Signing & Releases

If signing secrets (`KEYSTORE_BASE64`, `KEY_ALIAS`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`) are omitted, `assembleRelease` falls back to debug-key signing. Pushing a `v*` tag triggers [Release VoicePad](.github/workflows/release.yml); [colab/VoicePad_Colab_Release.ipynb](colab/VoicePad_Colab_Release.ipynb) provides a Colab fallback.
