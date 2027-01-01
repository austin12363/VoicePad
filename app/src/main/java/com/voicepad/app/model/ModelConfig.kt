package com.voicepad.app.model

import android.content.Context
import com.voicepad.app.BuildConfig
import java.io.File
import java.util.Locale

data class ModelFileSpec(
    val fileName: String,
    val expectedBytes: Long,
    val expectedSha256: String,
)

enum class WhisperModelVariant(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val tagline: String,
    val dirName: String,
    val huggingFaceRepo: String,
    val featureDim: Int,
    val estimatedRamBytes: Long,
    val recommendedMinTier: DeviceTier,
    val encoderSpec: ModelFileSpec,
    val decoderSpec: ModelFileSpec,
    val tokensSpec: ModelFileSpec,
) {
    BASE(
        id = "base",
        displayName = "Whisper Base (int8)",
        shortLabel = "Base",
        tagline = "Ultra-lightweight & fast · Ideal for 4–6 GB RAM phones",
        dirName = "whisper-base",
        huggingFaceRepo = "csukuangfj/sherpa-onnx-whisper-base",
        featureDim = 80,
        estimatedRamBytes = 250_000_000L,
        recommendedMinTier = DeviceTier.ENTRY_LOW_RAM,
        encoderSpec = ModelFileSpec(
            fileName = "base-encoder.int8.onnx",
            expectedBytes = 29_120_534L,
            expectedSha256 = "0b8fb1304b6109976038efff5ace81720e00386f3ff6b54ee8c75291ca0a1e11",
        ),
        decoderSpec = ModelFileSpec(
            fileName = "base-decoder.int8.onnx",
            expectedBytes = 130_672_026L,
            expectedSha256 = "9759d217388a01b3a4c7c15533201067b48ae819c4daafc8624e64b9409dc02d",
        ),
        tokensSpec = ModelFileSpec(
            fileName = "base-tokens.txt",
            expectedBytes = 816_730L,
            expectedSha256 = "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126",
        ),
    ),
    SMALL(
        id = "small",
        displayName = "Whisper Small (int8)",
        shortLabel = "Small",
        tagline = "Balanced speed & accuracy · Safe default for 6–8 GB RAM",
        dirName = "whisper-small",
        huggingFaceRepo = "csukuangfj/sherpa-onnx-whisper-small",
        featureDim = 80,
        estimatedRamBytes = 650_000_000L,
        recommendedMinTier = DeviceTier.MID_RANGE,
        encoderSpec = ModelFileSpec(
            fileName = "small-encoder.int8.onnx",
            expectedBytes = 112_442_483L,
            expectedSha256 = "4cbe7b22fa9026b843b60a68640c747de05bafb1a11b57edc0e66c232d9f33a9",
        ),
        decoderSpec = ModelFileSpec(
            fileName = "small-decoder.int8.onnx",
            expectedBytes = 262_226_114L,
            expectedSha256 = "acad50b5c782696e91b55914cc5ab4f756f1532f76e22aa6fc615f39fb69a8ee",
        ),
        tokensSpec = ModelFileSpec(
            fileName = "small-tokens.txt",
            expectedBytes = 816_730L,
            expectedSha256 = "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126",
        ),
    ),
    LARGE_V3_TURBO(
        id = "large-v3-turbo",
        displayName = "Whisper Large-v3-Turbo (int8)",
        shortLabel = "Large-v3-Turbo",
        tagline = "Highest multilingual & Taglish accuracy · 128-mel",
        dirName = "whisper-large-v3-turbo",
        huggingFaceRepo = "csukuangfj/sherpa-onnx-whisper-turbo",
        featureDim = 128,
        estimatedRamBytes = 1_850_000_000L,
        recommendedMinTier = DeviceTier.ULTRA_FLAGSHIP,
        encoderSpec = ModelFileSpec(
            fileName = "turbo-encoder.int8.onnx",
            expectedBytes = 674_716_297L,
            expectedSha256 = "b02dcdf54f348741e93fe732b67d933c8dcb6735655f710640143081db38878b",
        ),
        decoderSpec = ModelFileSpec(
            fileName = "turbo-decoder.int8.onnx",
            expectedBytes = 361_080_764L,
            expectedSha256 = "20accd02388482eb3a46bd615631adfdc85e1eb2c7db9ea3f02a40ffe6b81547",
        ),
        tokensSpec = ModelFileSpec(
            fileName = "turbo-tokens.txt",
            expectedBytes = 816_730L,
            expectedSha256 = "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126",
        ),
    ),
    LARGE_V3(
        id = "large-v3",
        displayName = "Whisper Large-v3 (int8)",
        shortLabel = "Large-v3",
        tagline = "Full 1.55B encoder-decoder · Maximum multilingual accuracy (12+ GB RAM)",
        dirName = "whisper-large-v3",
        huggingFaceRepo = "csukuangfj/sherpa-onnx-whisper-large-v3",
        featureDim = 128,
        estimatedRamBytes = 2_650_000_000L,
        recommendedMinTier = DeviceTier.ULTRA_FLAGSHIP,
        encoderSpec = ModelFileSpec(
            fileName = "large-v3-encoder.int8.onnx",
            expectedBytes = 766_671_985L,
            expectedSha256 = "d531cf17248acc43e8c09b472a0877055e770877857a5332fc1304b36534ec85",
        ),
        decoderSpec = ModelFileSpec(
            fileName = "large-v3-decoder.int8.onnx",
            expectedBytes = 1_008_265_203L,
            expectedSha256 = "ebc6bfd88e162a46cb3edee8a7e727e1dcbc65cabecb19e2573695e4d495e1af",
        ),
        tokensSpec = ModelFileSpec(
            fileName = "large-v3-tokens.txt",
            expectedBytes = 816_730L,
            expectedSha256 = "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126",
        ),
    );

    val requiredFiles: List<ModelFileSpec>
        get() = listOf(encoderSpec, decoderSpec, tokensSpec)

    val totalBytes: Long
        get() = requiredFiles.sumOf { it.expectedBytes }

    companion object {
        fun fromNameOrNull(raw: String?): WhisperModelVariant? {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
                ?: return null
            return entries.firstOrNull {
                it.name.lowercase(Locale.ROOT) == normalized || it.id == normalized
            }
        }

        fun fromName(raw: String?): WhisperModelVariant =
            fromNameOrNull(raw) ?: SMALL
    }
}

object ModelConfig {
    const val MODEL_DIR_NAME = "whisper-small"
    const val LEGACY_CLEANUP_MODEL_DIR_NAME = "cleanup-llm"

    val ENCODER_SPEC: ModelFileSpec = WhisperModelVariant.SMALL.encoderSpec
    val DECODER_SPEC: ModelFileSpec = WhisperModelVariant.SMALL.decoderSpec
    val TOKENS_SPEC: ModelFileSpec = WhisperModelVariant.SMALL.tokensSpec
    val REQUIRED_FILES: List<ModelFileSpec> = WhisperModelVariant.SMALL.requiredFiles
    val TOTAL_MODEL_BYTES: Long = WhisperModelVariant.SMALL.totalBytes

    fun primaryUrl(
        fileName: String,
        versionName: String = BuildConfig.VERSION_NAME,
    ): String {
        val normalizedVersion = versionName.trim().removePrefix("v")
        return "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}" +
            "/releases/download/v$normalizedVersion/$fileName"
    }

    fun fallbackUrl(
        variant: WhisperModelVariant,
        fileName: String,
    ): String = "https://huggingface.co/${variant.huggingFaceRepo}/resolve/main/$fileName"

    fun fallbackUrl(fileName: String): String =
        fallbackUrl(WhisperModelVariant.SMALL, fileName)

    fun modelDir(
        context: Context,
        variant: WhisperModelVariant = WhisperModelVariant.SMALL,
    ): File = File(context.filesDir, variant.dirName)

    fun modelFile(
        context: Context,
        spec: ModelFileSpec,
        variant: WhisperModelVariant = WhisperModelVariant.SMALL,
    ): File = File(modelDir(context, variant), spec.fileName)

    fun partFile(
        context: Context,
        spec: ModelFileSpec,
        variant: WhisperModelVariant = WhisperModelVariant.SMALL,
    ): File = File(modelDir(context, variant), "${spec.fileName}.part")
}
