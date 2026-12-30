package com.voicepad.app.model

import com.voicepad.app.BuildConfig
import org.junit.Assert.assertEquals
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
}
