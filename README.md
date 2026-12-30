# VoicePad

VoicePad is an offline-first Android voice recorder and transcriber designed for private, on-device speech-to-text powered by Whisper `small` (int8) via [`sherpa-onnx`](https://github.com/k2-fsa/sherpa-onnx).

## Core Features & Privacy

- **100% on-device after setup** — Once the Whisper model files are downloaded during onboarding, all recording, playback, and transcription happen locally with zero cloud audio uploads.
- **Compact Opus recording** — Captures audio as Opus `.ogg` at 16 kHz / mono / 24 kbps for clean speech quality and small storage footprint.
- **Whisper `small` (int8) transcription** — Runs locally through `sherpa-onnx` (`2.0.4`, static-linked ONNX Runtime) with no external server required.
- **99+ languages** — Supports Auto-Detect and explicit language selection, including Tagalog and Taglish.
- **Material 3 Expressive UI** — Uses Material 3 Expressive components, Dynamic Color support, and bundled SIL-OFL variable fonts (`Plus Jakarta Sans` and `JetBrains Mono`).
- **Reliable background execution** — Records via a microphone foreground service and schedules model downloads and transcription through WorkManager (`dataSync` foreground service).

## Architecture Overview

Application code lives under `app/src/main/java/com/voicepad/app/`:

| Package | Responsibility |
| --- | --- |
| `audio/` | Foreground recording service (`AudioRecorderService`), Opus `.ogg` capture, waveform metering, and Media3 playback. |
| `data/` | Room database, entities, DAOs, repositories, and DataStore preferences. |
| `model/` | Whisper model metadata, download/verification state, and version-matched WorkManager download pipeline. |
| `speech/` | On-device `sherpa-onnx` Whisper recognizer integration and background transcription workers. |
| `ui/` | Jetpack Compose Material 3 Expressive screens, navigation, theming, and bundled typography. |
| `util/` | Shared formatting utilities (timers, durations, decimal file sizes, download progress, filename sanitization). |

## First-Run Onboarding & Model Downloads

VoicePad guides new users through a 5-step first-run onboarding flow to grant permissions, pick preferences, and fetch the Whisper `small` (int8) model bundle (**375.5 MB** / `375,485,327` bytes total):

1. **Primary source — GitHub Release:** Downloads version-matched model assets from the GitHub Release corresponding to `BuildConfig.VERSION_NAME` (`v<version>`).
2. **Fallback source — Hugging Face:** Falls back to [`csukuangfj/sherpa-onnx-whisper-small`](https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small) if the release asset is unavailable.

Every downloaded file is verified against its expected byte size and SHA-256 digest before use:

| File | Size (bytes) | SHA-256 |
| --- | ---: | --- |
| `small-encoder.int8.onnx` | `112442483` | `4cbe7b22fa9026b843b60a68640c747de05bafb1a11b57edc0e66c232d9f33a9` |
| `small-decoder.int8.onnx` | `262226114` | `acad50b5c782696e91b55914cc5ab4f756f1532f76e22aa6fc615f39fb69a8ee` |
| `small-tokens.txt` | `816730` | `b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126` |

## Platform & ABI Support

- **Minimum OS:** Android 10 (API 29)
- **Target / Compile SDK:** `targetSdk 35` / `compileSdk 37.1` (`build-tools 36.0.0`)
- **Toolchain:** AGP `9.3.3` (built-in Kotlin `2.3.21`), Gradle `9.5.0`, KSP `2.3.9`
- **ABI:** `arm64-v8a` only (other ABIs are filtered out via `ndk.abiFilters`)

## Local Build & Test

### Prerequisites

- JDK 21 (bytecode targets JVM 17)
- Android SDK with `platforms;android-37.1` and `build-tools;36.0.0`, configured via `ANDROID_HOME` or `local.properties` (`sdk.dir=/path/to/android-sdk`)

> The Gradle `downloadSherpaOnnxAar` task runs automatically before `preBuild`, downloading and SHA-256 verifying `app/libs/sherpa-onnx-static-link-onnxruntime-2.0.4.aar` (`42,076,452` bytes, SHA-256 `0a8a733aeec4da28f0a22375606ee1c7d8b9c7125babd707a9a0d4e3a3975087`). The downloaded AAR is gitignored.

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

For local signed builds, provide `KEYSTORE_FILE`, `KEY_ALIAS`, `KEYSTORE_PASSWORD`, and `KEY_PASSWORD` as environment variables or Gradle properties. Keystore files (`*.jks`, `*.keystore`) are gitignored, and CI deletes its decoded temporary keystore in an `always()` cleanup step.

## Automated Releases

The [Release VoicePad](.github/workflows/release.yml) GitHub Actions workflow runs when pushing a `v*` tag or via manual `workflow_dispatch` (with an optional `tag_name` input defaulting to `v1.0.0`):

```bash
git tag v1.0.0
git push origin v1.0.0
```

For tag `v1.0.0`, the workflow:

1. Resolves `release_tag = v1.0.0` and `version_name = 1.0.0` (embedding `BuildConfig.VERSION_NAME = "1.0.0"`).
2. Builds `VoicePad-v1.0.0.apk` with optional release keystore signing (or debug-key fallback).
3. Downloads the 3 Whisper `small` (int8) ONNX files from Hugging Face and verifies exact byte sizes and SHA-256 checksums.
4. Removes any temporary decoded keystore file.
5. Creates or updates the `v1.0.0` GitHub Release with generated release notes and attaches:
   - `VoicePad-v1.0.0.apk`
   - `small-encoder.int8.onnx`
   - `small-decoder.int8.onnx`
   - `small-tokens.txt`
   - `models.sha256`

## Build & Release with Google Colab (Fallback)

If GitHub Actions runners are queued or unavailable, you can compile `VoicePad`, verify all 3 Whisper `small` (int8) models, download the APK, and publish the full GitHub Release (with release notes and all 5 assets) directly from Google Colab:

[![Open In Colab](https://colab.research.google.com/assets/colab-badge.svg)](https://colab.research.google.com/github/austin12363/VoicePad/blob/main/colab/VoicePad_Colab_Release.ipynb)

1. Open [colab/VoicePad_Colab_Release.ipynb](colab/VoicePad_Colab_Release.ipynb) in Google Colab.
2. In Cell 1, confirm `RELEASE_TAG` (e.g. `v1.0.0`) and `GIT_REF` (`main` or a tag).
3. To publish the GitHub Release from Cell 5, add a fine-grained GitHub PAT named `GITHUB_TOKEN` in **Colab Secrets** (key icon in the left sidebar) — or enter it when prompted — with:
   - **Repository access:** `Only select repositories` → `austin12363/VoicePad`
   - **Permissions → Repository permissions → Contents:** `Read and write`
4. Run **Runtime → Run all**. The notebook builds `VoicePad-<tag>.apk`, downloads and SHA-256-verifies the 3 Whisper model files, publishes all 5 assets with release notes to GitHub Releases, and downloads the APK to your browser (with optional Google Drive backup).

