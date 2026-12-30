package com.voicepad.app.model

import android.content.Context
import com.voicepad.app.BuildConfig
import java.io.File

data class ModelFileSpec(
    val fileName: String,
    val expectedBytes: Long,
    val expectedSha256: String,
)

object ModelConfig {
    const val MODEL_DIR_NAME = "whisper-small"

    val ENCODER_SPEC = ModelFileSpec(
        fileName = "small-encoder.int8.onnx",
        expectedBytes = 112_442_483L,
        expectedSha256 = "4cbe7b22fa9026b843b60a68640c747de05bafb1a11b57edc0e66c232d9f33a9",
    )

    val DECODER_SPEC = ModelFileSpec(
        fileName = "small-decoder.int8.onnx",
        expectedBytes = 262_226_114L,
        expectedSha256 = "acad50b5c782696e91b55914cc5ab4f756f1532f76e22aa6fc615f39fb69a8ee",
    )

    val TOKENS_SPEC = ModelFileSpec(
        fileName = "small-tokens.txt",
        expectedBytes = 816_730L,
        expectedSha256 = "b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126",
    )

    val REQUIRED_FILES: List<ModelFileSpec> = listOf(
        ENCODER_SPEC,
        DECODER_SPEC,
        TOKENS_SPEC,
    )

    val TOTAL_MODEL_BYTES: Long = REQUIRED_FILES.sumOf { it.expectedBytes }

    fun primaryUrl(
        fileName: String,
        versionName: String = BuildConfig.VERSION_NAME,
    ): String {
        val normalizedVersion = versionName.trim().removePrefix("v")
        return "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}" +
            "/releases/download/v$normalizedVersion/$fileName"
    }

    fun fallbackUrl(fileName: String): String =
        "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small/resolve/main/$fileName"

    fun modelDir(context: Context): File = File(context.filesDir, MODEL_DIR_NAME)

    fun modelFile(context: Context, spec: ModelFileSpec): File =
        File(modelDir(context), spec.fileName)

    fun partFile(context: Context, spec: ModelFileSpec): File =
        File(modelDir(context), "${spec.fileName}.part")
}
