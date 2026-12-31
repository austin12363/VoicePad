# VoicePad

VoicePad is an offline-first Android voice recorder and transcriber designed for private, on-device speech-to-text powered by adaptive Whisper (`base`, `small`, `large-v3-turbo` int8) and optional speaker embeddings via [`sherpa-onnx`](https://github.com/k2-fsa/sherpa-onnx).

## Core Features & Privacy

- **100% on-device after setup** — Once Whisper (and optional voiceprint) model files are downloaded, all recording, playback, speaker distinction, and transcription happen locally with zero cloud audio uploads.
- **Fluid 3-stage morphing recorder** — Tapping **Record** immediately starts recording and morphs continuously across `Record Pill → Mini Popup → Full Studio` via `SharedTransitionLayout` with instant capture, predictive back gestures, an animated waveform launch icon (`core-splashscreen`), and zero white-flash route transitions.
- **Balanced live waveform & clean recorder controls** — DC-removed RMS metering mapped through a `-44..-2 dBFS` perceptual gamma curve keeps quiet rooms flat while normal speech breathes dynamically. Quick language chips (`Auto`, `Taglish`, `TL`, `EN`) tuck neatly into the top-right popover above a halo-free capsule transport dock.
- **Compact Material 3 Expressive Library, smart naming & groups** — Date-grouped connected cards (`TODAY`, `YESTERDAY`, `EARLIER`) with non-redundant timestamps, dual auto-titling (built-in 0 MB instant Taglish-preserving headlines by default plus optional downloadable **Gemma 3 270M Instruct** `Q4_K_M` AI Smart Titles in Setup and Settings — never overwriting manual renames), custom color/icon **Groups** (Room v2 non-destructive migration), and bulk selection (group, rename, share, delete).
- **Multi-mic detection & true Stereo recording** — Detects built-in/external microphones and stereo support in Setup and Settings; records mono or 48 kHz stereo across **Opus (`.ogg`)**, **AAC (`.m4a`)**, and **MP3 (`.mp3`, joint stereo)** with preset or custom kbps bitrates and mic input presets (`Standard`, `Camcorder`, `Raw`).
- **Live chunk-by-chunk reveal & organic breathing indicator** — Shows transcribed chunks progressively inside a breathing scalloped card while offline Whisper finishes decoding, with 1-indexed chunk counts and unclipped action chips.
- **Acoustic word-sync playback highlighting** — Uses voiced-speech energy CDF alignment with trimmed speech bounds and Tagalog/English syllable weighting (40 Hz playback ticker) so highlighted words track spoken bursts and wait naturally over mid-sentence pauses. Tap any word to seek.
- **Optional Multi-Voice Speaker ID** — Downloads the SHA-256-verified `3dspeaker_speech_eres2net_sv_en_voxceleb_16k.onnx` model (`26.5 MB`) on demand to cluster turns into renameable `Speaker 1`, `Speaker 2`, etc. locally with adjustable sensitivity (`Fewer` / `Balanced` / `More`).
- **Approachable Whisper tuning** — One-tap presets (`Balanced`, `Taglish & Fast Turns`, `Deep Accuracy`) plus collapsible fine-tune controls for chunk window, pause gap, tail padding, thread count, and silence hallucination filtering.
- **Adaptive 3-tier device detection (`DeviceTierDetector`)** — Inspects `ActivityManager.MemoryInfo`, CPU cores, `Build.SOC_MODEL`, and ABIs:
  - **Tier 1 — Ultra / Flagship** (`>= 10 GB` RAM, 8+ ARM64 cores): Defaults to `whisper-large-v3-turbo` (int8, 128-mel), `4–6` inference threads.
  - **Tier 2 — Mid-Range** (`6–10 GB` RAM): Defaults to `whisper-small` (int8, 80-mel), `4` threads (`large-v3-turbo` selectable with a RAM headroom warning).
  - **Tier 3 — Entry / Low-RAM** (`< 6 GB` RAM or `isLowRamDevice`): Defaults to `whisper-base` (int8, 80-mel), `2–4` threads, strict sequential chunk release.
- **In-app Software Updates & Changelogs** — Checks GitHub Releases directly from Settings, displays release notes/changelogs, verifies downloaded APK SHA-256 checksums, and installs via `FileProvider`.
- **Material 3 Expressive & AMOLED Dark UI** — Dynamic Color support, optional pure-black (`#000000`) **AMOLED Dark** mode, overhauled 4-step Setup and connected Settings cards, and bundled SIL-OFL variable fonts (`Plus Jakarta Sans` and `JetBrains Mono`).

## Architecture Overview

Application code lives under `app/src/main/java/com/voicepad/app/`:

| Package | Responsibility |
| --- | --- |
| `audio/` | Foreground `AudioRecord` service (`AudioRecorderService`), `MicrophoneCapabilityDetector`, mono/stereo encoders (Opus `.ogg` with RFC 3533 EOS patcher, AAC-LC `.m4a`, pure-Java LAME MP3 `.mp3`), `RecordingSaveCoordinator`, `AudioChunker`, DC-removed RMS `WaveformNormalizer`, and 40 Hz Media3 playback. |
| `data/` | Room v2 database (`recordings` + `recording_groups`, `MIGRATION_1_2`), DAOs, repositories, and DataStore preferences (AMOLED dark, codec/bitrate, stereo/input preset, dual auto-title, Whisper tuning, and speaker ID sensitivity). |
| `model/` | `DeviceTierDetector`, `WhisperModelVariant` (`BASE`, `SMALL`, `LARGE_V3_TURBO`), 99+ language + Taglish specs, and resumable WorkManager download worker (`ModelDownloadWorker`). |
| `speech/` | Single-threaded `SpeechInferenceDispatcher`, `WhisperEngine`, `WhisperTuningConfig`, `AiTitleEngine` (optional Gemma 3 270M Instruct via `llama-android`), `SpeakerDiarizerEngine`, pure-Kotlin `SpeakerClusterer`, and background `TranscriptionWorker` with live partial chunk updates. |
| `update/` | `SemverComparator` and `AppUpdateManager` (GitHub Releases API, changelog parsing, SHA-256 verification, `FileProvider` install intent). |
| `ui/` | Jetpack Compose Material 3 Expressive screens (4-step `OnboardingScreen` + `OnboardingSteps`, date/group-filtered `LibraryScreen` with `MorphingMiniRecorder`, `RecorderScreen`, `DetailScreen` with `BreathingTranscriptionCard` & speaker pills, and connected `SettingsScreen` + `SoftwareUpdateSheet`). |
| `util/` | `TitleGenerator`, `ExportUtils`, formatting helpers, and acoustic `WordTimingEstimator`. |

## Model Catalog & SHA-256 Verification

All Whisper downloads try the matching GitHub Release asset first (`BuildConfig.VERSION_NAME`) and fall back automatically to Hugging Face with HTTP `Range` resume and exact SHA-256 verification.

| Model | Source | Total Size | Est. RAM | Purpose |
| --- | --- | ---: | ---: | --- |
| `whisper-base` | `csukuangfj/sherpa-onnx-whisper-base` | 160.6 MB (`160,609,290` B) | ~250 MB | Tier 3 default ASR |
| `whisper-small` | `csukuangfj/sherpa-onnx-whisper-small` | 375.5 MB (`375,485,327` B) | ~650 MB | Tier 2 default ASR |
| `whisper-large-v3-turbo` | `csukuangfj/sherpa-onnx-whisper-turbo` | 1.04 GB (`1,036,613,791` B) | ~1.85 GB | Tier 1 default ASR |
| `gemma-3-270M-it-Q4_K_M.gguf` | `lm-kit/gemma-3-270m-instruct-gguf` | 253.1 MB (`253,114,976` B) | ~450 MB | Optional AI Smart Titles |
| `3dspeaker_speech_eres2net_sv_en_voxceleb_16k.onnx` | `k2-fsa/sherpa-onnx` (`speaker-recongition-models`) | 26.5 MB (`26,485,264` B) | ~60 MB | Optional Multi-Voice Speaker ID |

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

#### Optional AI Smart Titles (Gemma 3 270M Instruct)

| File | Size (bytes) | SHA-256 |
| --- | ---: | --- |
| `gemma-3-270M-it-Q4_K_M.gguf` | `253114976` | `e28b323bc75925d6edc8d3f030268830bf53c59c296d77278ac24653403d9d47` |

#### Multi-Voice Speaker Embedding

| File | Size (bytes) | SHA-256 |
| --- | ---: | --- |
| `3dspeaker_speech_eres2net_sv_en_voxceleb_16k.onnx` | `26485264` | `c4947caf150b8502fdd75bbe4089b971ab1ec42e90ee3ba547faca2cde44d9ee` |

## Platform & ABI Support

- **Minimum OS:** Android 10 (API 29)
- **Target / Compile SDK:** `targetSdk 35` / `compileSdk 37.1` (`build-tools 36.0.0`)
- **Toolchain:** AGP `9.3.3` (built-in Kotlin `2.3.21`), Gradle `9.5.0`, KSP `2.3.9`
- **ABI:** `arm64-v8a` only (other ABIs are filtered out via `ndk.abiFilters`)

## Local Build & Test

> Gradle automatically downloads and SHA-256-verifies `sherpa-onnx-static-link-onnxruntime-2.0.4.aar`, `llama-android-0.1.1.aar` (`fdccf04c77de470004d7e54679bb918074ee9dbf31ea75af8c014d19c31e7501`), and `jump3r-1.0.5.jar` into `app/libs/` (gitignored) before `preBuild`.

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
./gradlew assembleRelease -PvoicepadVersionName=1.3.0
```

## Optional Release Signing & Releases

If signing secrets (`KEYSTORE_BASE64`, `KEY_ALIAS`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD`) are omitted, `assembleRelease` falls back to debug-key signing. Pushing a `v*` tag triggers [Release VoicePad](.github/workflows/release.yml); [colab/VoicePad_Colab_Release.ipynb](colab/VoicePad_Colab_Release.ipynb) provides a Colab fallback.
