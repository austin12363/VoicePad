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

enum class CleanupLlmModel(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val tagline: String,
    val huggingFaceRepo: String,
    val fileSpec: ModelFileSpec,
    val estimatedRamBytes: Long,
    val minTier: DeviceTier,
    val isQwen3ThinkingModel: Boolean,
) {
    QWEN25_3B_Q4_K_M(
        id = "qwen2.5-3b-q4_k_m",
        displayName = "Qwen2.5 3B Instruct (Q4_K_M)",
        shortLabel = "Qwen2.5 3B",
        tagline = "Highest Taglish & punctuation quality · Tier 1 flagship",
        huggingFaceRepo = "Qwen/Qwen2.5-3B-Instruct-GGUF",
        fileSpec = ModelFileSpec(
            fileName = "qwen2.5-3b-instruct-q4_k_m.gguf",
            expectedBytes = 2_104_932_768L,
            expectedSha256 = "626b4a6678b86442240e33df819e00132d3ba7dddfe1cdc4fbb18e0a9615c62d",
        ),
        estimatedRamBytes = 2_550_000_000L,
        minTier = DeviceTier.ULTRA_FLAGSHIP,
        isQwen3ThinkingModel = false,
    ),
    QWEN3_1_7B_Q4_K_M(
        id = "qwen3-1.7b-q4_k_m",
        displayName = "Qwen3 1.7B (Q4_K_M)",
        shortLabel = "Qwen3 1.7B",
        tagline = "Wispr-class lightweight formatter · Tier 1 & Tier 2",
        huggingFaceRepo = "unsloth/Qwen3-1.7B-GGUF",
        fileSpec = ModelFileSpec(
            fileName = "Qwen3-1.7B-Q4_K_M.gguf",
            expectedBytes = 1_107_409_472L,
            expectedSha256 = "b139949c5bd74937ad8ed8c8cf3d9ffb1e99c866c823204dc42c0d91fa181897",
        ),
        estimatedRamBytes = 1_450_000_000L,
        minTier = DeviceTier.MID_RANGE,
        isQwen3ThinkingModel = true,
    ),
    QWEN25_1_5B_Q4_K_M(
        id = "qwen2.5-1.5b-q4_k_m",
        displayName = "Qwen2.5 1.5B Instruct (Q4_K_M)",
        shortLabel = "Qwen2.5 1.5B",
        tagline = "Fast compact cleanup · Tier 1 & Tier 2",
        huggingFaceRepo = "Qwen/Qwen2.5-1.5B-Instruct-GGUF",
        fileSpec = ModelFileSpec(
            fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
            expectedBytes = 1_117_320_736L,
            expectedSha256 = "6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e",
        ),
        estimatedRamBytes = 1_450_000_000L,
        minTier = DeviceTier.MID_RANGE,
        isQwen3ThinkingModel = false,
    );

    companion object {
        fun fromNameOrNull(raw: String?): CleanupLlmModel? {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
                ?: return null
            return entries.firstOrNull {
                it.name.lowercase(Locale.ROOT) == normalized || it.id == normalized
            }
        }
    }
}

object ModelConfig {
    const val MODEL_DIR_NAME = "whisper-small"
    const val CLEANUP_MODEL_DIR_NAME = "cleanup-llm"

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

    fun cleanupFallbackUrl(model: CleanupLlmModel): String =
        "https://huggingface.co/${model.huggingFaceRepo}/resolve/main/${model.fileSpec.fileName}"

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

    fun cleanupModelDir(context: Context): File =
        File(context.filesDir, CLEANUP_MODEL_DIR_NAME)

    fun cleanupModelFile(context: Context, model: CleanupLlmModel): File =
        File(cleanupModelDir(context), model.fileSpec.fileName)

    fun cleanupPartFile(context: Context, model: CleanupLlmModel): File =
        File(cleanupModelDir(context), "${model.fileSpec.fileName}.part")
}
