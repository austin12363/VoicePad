package com.voicepad.app.model

import com.voicepad.app.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelConfigTest {

    @Test
    fun requiredFilesHaveExactSpecsAndTotalBytes() {
        assertEquals(3, ModelConfig.REQUIRED_FILES.size)
        assertEquals(
            listOf(
                "small-encoder.int8.onnx",
                "small-decoder.int8.onnx",
                "small-tokens.txt",
            ),
            ModelConfig.REQUIRED_FILES.map { it.fileName },
        )

        assertEquals(112_442_483L, ModelConfig.ENCODER_SPEC.expectedBytes)
        assertEquals(
            "4cbe7b22fa9026b843b60a68640c747de05bafb1a11b57edc0e66c232d9f33a9",
            ModelConfig.ENCODER_SPEC.expectedSha256,
        )

        assertEquals(262_226_114L, ModelConfig.DECODER_SPEC.expectedBytes)
        assertEquals(
            "acad50b5c782696e91b55914cc5ab4f756f1532f76e22aa6fc615f39fb69a8ee",
            ModelConfig.DECODER_SPEC.expectedSha256,
        )

        assertEquals(816_730L, ModelConfig.TOKENS_SPEC.expectedBytes)
        assertEquals(
            "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126",
            ModelConfig.TOKENS_SPEC.expectedSha256,
        )

        assertEquals(375_485_327L, ModelConfig.TOTAL_MODEL_BYTES)
        ModelConfig.REQUIRED_FILES.forEach { spec ->
            assertEquals(64, spec.expectedSha256.length)
            assertTrue(spec.expectedSha256.all { it in '0'..'9' || it in 'a'..'f' })
        }
    }

    @Test
    fun whisperBaseSpecsMatchVerifiedArtifacts() {
        val base = WhisperModelVariant.BASE
        assertEquals(
            listOf(
                "base-encoder.int8.onnx",
                "base-decoder.int8.onnx",
                "base-tokens.txt",
            ),
            base.requiredFiles.map { it.fileName },
        )
        assertEquals(29_120_534L, base.encoderSpec.expectedBytes)
        assertEquals(
            "0b8fb1304b6109976038efff5ace81720e00386f3ff6b54ee8c75291ca0a1e11",
            base.encoderSpec.expectedSha256,
        )
        assertEquals(130_672_026L, base.decoderSpec.expectedBytes)
        assertEquals(
            "9759d217388a01b3a4c7c15533201067b48ae819c4daafc8624e64b9409dc02d",
            base.decoderSpec.expectedSha256,
        )
        assertEquals(816_730L, base.tokensSpec.expectedBytes)
        assertEquals(
            "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126",
            base.tokensSpec.expectedSha256,
        )
        assertEquals(160_609_290L, base.totalBytes)
        assertEquals(80, base.featureDim)
        assertEquals(250_000_000L, base.estimatedRamBytes)
        assertEquals(DeviceTier.ENTRY_LOW_RAM, base.recommendedMinTier)
        assertEquals(
            "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-base/resolve/main/base-encoder.int8.onnx",
            ModelConfig.fallbackUrl(base, "base-encoder.int8.onnx"),
        )
    }

    @Test
    fun primaryUrlUsesBuildConfigVersionAndStripsLeadingV() {
        val defaultUrl = ModelConfig.primaryUrl("small-encoder.int8.onnx")
        val normalizedVersion = BuildConfig.VERSION_NAME.removePrefix("v")
        assertEquals(
            "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}" +
                "/releases/download/v$normalizedVersion/small-encoder.int8.onnx",
            defaultUrl,
        )

        assertEquals(
            "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}" +
                "/releases/download/v2.3.4/small-tokens.txt",
            ModelConfig.primaryUrl("small-tokens.txt", versionName = "v2.3.4"),
        )
        assertEquals(
            "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}" +
                "/releases/download/v2.3.4/small-tokens.txt",
            ModelConfig.primaryUrl("small-tokens.txt", versionName = "2.3.4"),
        )
    }

    @Test
    fun fallbackUrlPointsToHuggingFaceWhisperSmall() {
        assertEquals(
            "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small/resolve/main/small-decoder.int8.onnx",
            ModelConfig.fallbackUrl("small-decoder.int8.onnx"),
        )
    }

    @Test
    fun largeV3TurboSpecsAndVariantParsersMatchVerifiedArtifacts() {
        val turbo = WhisperModelVariant.LARGE_V3_TURBO
        assertEquals(
            listOf(
                "turbo-encoder.int8.onnx",
                "turbo-decoder.int8.onnx",
                "turbo-tokens.txt",
            ),
            turbo.requiredFiles.map { it.fileName },
        )
        assertEquals(674_716_297L, turbo.encoderSpec.expectedBytes)
        assertEquals(
            "b02dcdf54f348741e93fe732b67d933c8dcb6735655f710640143081db38878b",
            turbo.encoderSpec.expectedSha256,
        )
        assertEquals(361_080_764L, turbo.decoderSpec.expectedBytes)
        assertEquals(
            "20accd02388482eb3a46bd615631adfdc85e1eb2c7db9ea3f02a40ffe6b81547",
            turbo.decoderSpec.expectedSha256,
        )
        assertEquals(816_730L, turbo.tokensSpec.expectedBytes)
        assertEquals(
            "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126",
            turbo.tokensSpec.expectedSha256,
        )
        assertEquals(1_036_613_791L, turbo.totalBytes)
        assertEquals(128, turbo.featureDim)
        assertEquals(1_850_000_000L, turbo.estimatedRamBytes)
        assertEquals(DeviceTier.ULTRA_FLAGSHIP, turbo.recommendedMinTier)
        assertEquals(80, WhisperModelVariant.SMALL.featureDim)
        assertEquals(650_000_000L, WhisperModelVariant.SMALL.estimatedRamBytes)
        assertEquals(DeviceTier.MID_RANGE, WhisperModelVariant.SMALL.recommendedMinTier)

        turbo.requiredFiles.forEach { spec ->
            assertEquals(64, spec.expectedSha256.length)
            assertTrue(spec.expectedSha256.all { it in '0'..'9' || it in 'a'..'f' })
        }

        assertEquals(
            "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-turbo/resolve/main/turbo-encoder.int8.onnx",
            ModelConfig.fallbackUrl(turbo, "turbo-encoder.int8.onnx"),
        )

        assertNull(WhisperModelVariant.fromNameOrNull(null))
        assertNull(WhisperModelVariant.fromNameOrNull(""))
        assertNull(WhisperModelVariant.fromNameOrNull("unknown"))
        assertEquals(WhisperModelVariant.BASE, WhisperModelVariant.fromNameOrNull("base"))
        assertEquals(WhisperModelVariant.SMALL, WhisperModelVariant.fromName(null))
        assertEquals(WhisperModelVariant.SMALL, WhisperModelVariant.fromName("unknown"))
        assertEquals(WhisperModelVariant.SMALL, WhisperModelVariant.fromName("small"))
        assertEquals(WhisperModelVariant.LARGE_V3_TURBO, WhisperModelVariant.fromName("large-v3-turbo"))
        assertEquals(WhisperModelVariant.LARGE_V3_TURBO, WhisperModelVariant.fromName("LARGE_V3_TURBO"))
    }

    @Test
    fun cleanupLlmModelsHaveVerifiedSpecsAndUrls() {
        val qwen3b = CleanupLlmModel.QWEN25_3B_Q4_K_M
        assertEquals("qwen2.5-3b-instruct-q4_k_m.gguf", qwen3b.fileSpec.fileName)
        assertEquals(2_104_932_768L, qwen3b.fileSpec.expectedBytes)
        assertEquals(
            "626b4a6678b86442240e33df819e00132d3ba7dddfe1cdc4fbb18e0a9615c62d",
            qwen3b.fileSpec.expectedSha256,
        )
        assertEquals(DeviceTier.ULTRA_FLAGSHIP, qwen3b.minTier)
        assertFalse(qwen3b.isQwen3ThinkingModel)

        val qwen3_1_7b = CleanupLlmModel.QWEN3_1_7B_Q4_K_M
        assertEquals("Qwen3-1.7B-Q4_K_M.gguf", qwen3_1_7b.fileSpec.fileName)
        assertEquals(1_107_409_472L, qwen3_1_7b.fileSpec.expectedBytes)
        assertEquals(
            "b139949c5bd74937ad8ed8c8cf3d9ffb1e99c866c823204dc42c0d91fa181897",
            qwen3_1_7b.fileSpec.expectedSha256,
        )
        assertEquals(DeviceTier.MID_RANGE, qwen3_1_7b.minTier)
        assertTrue(qwen3_1_7b.isQwen3ThinkingModel)

        val qwen25_1_5b = CleanupLlmModel.QWEN25_1_5B_Q4_K_M
        assertEquals("qwen2.5-1.5b-instruct-q4_k_m.gguf", qwen25_1_5b.fileSpec.fileName)
        assertEquals(1_117_320_736L, qwen25_1_5b.fileSpec.expectedBytes)
        assertEquals(
            "6a1a2eb6d15622bf3c96857206351ba97e1af16c30d7a74ee38970e434e9407e",
            qwen25_1_5b.fileSpec.expectedSha256,
        )
        assertEquals(DeviceTier.MID_RANGE, qwen25_1_5b.minTier)
        assertFalse(qwen25_1_5b.isQwen3ThinkingModel)

        CleanupLlmModel.entries.forEach { model ->
            assertEquals(64, model.fileSpec.expectedSha256.length)
            assertTrue(model.fileSpec.expectedSha256.all { it in '0'..'9' || it in 'a'..'f' })
            assertEquals(
                "https://huggingface.co/${model.huggingFaceRepo}/resolve/main/${model.fileSpec.fileName}",
                ModelConfig.cleanupFallbackUrl(model),
            )
            assertEquals(model, CleanupLlmModel.fromNameOrNull(model.id))
            assertEquals(model, CleanupLlmModel.fromNameOrNull(model.name))
        }
        assertNull(CleanupLlmModel.fromNameOrNull(null))
        assertNull(CleanupLlmModel.fromNameOrNull("invalid"))
    }
}
