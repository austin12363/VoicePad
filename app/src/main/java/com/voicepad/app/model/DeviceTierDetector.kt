package com.voicepad.app.model

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import java.util.Locale

enum class DeviceTier(
    val tierNumber: Int,
    val badgeLabel: String,
    val displayName: String,
) {
    ULTRA_FLAGSHIP(
        tierNumber = 1,
        badgeLabel = "TIER 1 · ULTRA",
        displayName = "Ultra / Flagship",
    ),
    MID_RANGE(
        tierNumber = 2,
        badgeLabel = "TIER 2 · MID-RANGE",
        displayName = "Mid-Range",
    ),
    ENTRY_LOW_RAM(
        tierNumber = 3,
        badgeLabel = "TIER 3 · ENTRY",
        displayName = "Entry / Low-RAM",
    ),
}

enum class ModelHeadroomStatus {
    RECOMMENDED,
    SAFE,
    EXCEEDS_HEADROOM,
    HIGH_OOM_RISK,
}

data class DeviceCapabilities(
    val tier: DeviceTier,
    val totalMemBytes: Long,
    val availMemBytes: Long,
    val isLowRamDevice: Boolean,
    val cpuCoreCount: Int,
    val socModel: String,
    val supportedAbis: List<String>,
    val isArm64: Boolean,
    val isFlagshipSoc: Boolean,
    val recommendedAsrModel: WhisperModelVariant,
    val recommendedThreads: Int,
    val defaultCleanupLlmEnabled: Boolean,
    val allowedCleanupModels: List<CleanupLlmModel>,
    val defaultCleanupModel: CleanupLlmModel?,
) {
    val totalRamGb: Double
        get() = totalMemBytes.coerceAtLeast(0L).toDouble() / 1_000_000_000.0

    val availRamGb: Double
        get() = availMemBytes.coerceAtLeast(0L).toDouble() / 1_000_000_000.0

    val isCleanupLlmSupported: Boolean
        get() = allowedCleanupModels.isNotEmpty()

    fun formattedRamLabel(): String {
        if (totalMemBytes <= 0L) return "Unknown RAM"
        return "${String.format(Locale.US, "%.1f", totalRamGb)} GB RAM"
    }

    fun formattedSummary(): String = buildString {
        append(formattedRamLabel())
        val trimmedSoc = socModel.trim()
        if (trimmedSoc.isNotEmpty() && !trimmedSoc.equals("unknown", ignoreCase = true)) {
            append(" · ")
            append(trimmedSoc)
        }
        append(" · ")
        append(cpuCoreCount)
        append(if (cpuCoreCount == 1) " core" else " cores")
        append(" · ")
        append(recommendedThreads)
        append(if (recommendedThreads == 1) " thread" else " threads")
    }

    fun headroomFor(variant: WhisperModelVariant): ModelHeadroomStatus {
        if (variant == recommendedAsrModel) return ModelHeadroomStatus.RECOMMENDED
        return when (tier) {
            DeviceTier.ULTRA_FLAGSHIP -> ModelHeadroomStatus.SAFE
            DeviceTier.MID_RANGE -> when (variant) {
                WhisperModelVariant.BASE -> ModelHeadroomStatus.SAFE
                WhisperModelVariant.SMALL -> ModelHeadroomStatus.RECOMMENDED
                WhisperModelVariant.LARGE_V3_TURBO -> ModelHeadroomStatus.EXCEEDS_HEADROOM
            }
            DeviceTier.ENTRY_LOW_RAM -> when (variant) {
                WhisperModelVariant.BASE -> ModelHeadroomStatus.RECOMMENDED
                WhisperModelVariant.SMALL -> {
                    if (isLowRamDevice || totalMemBytes < LOW_RAM_SMALL_CAUTION_BYTES) {
                        ModelHeadroomStatus.EXCEEDS_HEADROOM
                    } else {
                        ModelHeadroomStatus.SAFE
                    }
                }
                WhisperModelVariant.LARGE_V3_TURBO -> ModelHeadroomStatus.HIGH_OOM_RISK
            }
        }
    }

    fun warningMessageFor(variant: WhisperModelVariant): String? = when (headroomFor(variant)) {
        ModelHeadroomStatus.RECOMMENDED,
        ModelHeadroomStatus.SAFE,
        -> null
        ModelHeadroomStatus.EXCEEDS_HEADROOM ->
            "${variant.displayName} uses ~${formatEstimatedRamGb(variant.estimatedRamBytes)} RAM " +
                "and exceeds safe headroom on ${formattedRamLabel()} devices. " +
                "Transcription may be slower or interrupted by Android memory limits."
        ModelHeadroomStatus.HIGH_OOM_RISK ->
            "${variant.displayName} uses ~${formatEstimatedRamGb(variant.estimatedRamBytes)} RAM " +
                "on a ${tier.displayName} device (${formattedRamLabel()}). " +
                "High risk of out-of-memory kills (lmkd) during transcription."
    }

    private companion object {
        const val LOW_RAM_SMALL_CAUTION_BYTES: Long = 4_000_000_000L

        fun formatEstimatedRamGb(bytes: Long): String {
            if (bytes >= 1_000_000_000L) {
                return "${String.format(Locale.US, "%.1f", bytes / 1_000_000_000.0)} GB"
            }
            return "${(bytes / 1_000_000L).coerceAtLeast(1L)} MB"
        }
    }
}

/**
 * Runtime hardware classifier that assigns devices into 3 adaptive ASR and
 * Stage 2 cleanup LLM tiers using [ActivityManager.MemoryInfo], CPU cores,
 * [Build.SOC_MODEL], and [Build.SUPPORTED_ABIS].
 */
object DeviceTierDetector {
    /**
     * `ActivityManager.MemoryInfo.totalMem` reports kernel-usable RAM after
     * GPU/modem/TEE carveouts (~10.7–11.6 GB on 12 GB phones, ~7.0–7.9 GB on 8 GB,
     * ~5.2–5.8 GB on 6 GB). Thresholds follow the explicit 10 GB / 6 GB tier spec.
     */
    const val TIER1_MIN_TOTAL_MEM_BYTES: Long = 10_000_000_000L
    const val TIER2_MIN_TOTAL_MEM_BYTES: Long = 6_000_000_000L
    const val TIER2_CLEANUP_MIN_AVAIL_MEM_BYTES: Long = 2_500_000_000L
    const val UNLOAD_ASR_THRESHOLD_AVAIL_MEM_BYTES: Long = 3_500_000_000L
    private const val ENTRY_STRICT_TWO_THREAD_MEM_BYTES: Long = 4_000_000_000L

    private val FLAGSHIP_SOC_REGEX = Regex(
        pattern = buildString {
            append("""\b(""")
            append("""dimensity[\s_-]*(8300|8400|9000|9200|9300|9400|9500)""")
            append("""|mt6897|mt6899|mt6983|mt6985|mt6989|mt6991""")
            append("""|snapdragon[\s_-]*8s?(\s*gen\s*[1-4]|\s*elite)?""")
            append("""|sm8450|sm8475|sm8550|sm8635|sm8650|sm8750""")
            append("""|tensor[\s_-]*g[2-5]""")
            append("""|exynos[\s_-]*(2200|2400|2500)""")
            append("""|kirin[\s_-]*(9000|9010|9020)""")
            append(""")\b""")
        },
        option = RegexOption.IGNORE_CASE,
    )

    private val LOW_END_SOC_REGEX = Regex(
        pattern = buildString {
            append("""\b(""")
            append("""helio[\s_-]*[gap]\d+""")
            append("""|mt67\d{2}""")
            append("""|snapdragon[\s_-]*[46]\d{2}""")
            append("""|sm[46]\d{3}""")
            append("""|unisoc|spreadtrum|\bt6\d{2}\b|\bsc98\d{2}\b""")
            append("""|exynos[\s_-]*(850|1280|1330)""")
            append(""")\b""")
        },
        option = RegexOption.IGNORE_CASE,
    )

    fun detect(context: Context): DeviceCapabilities {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        val hasMemInfo = runCatching {
            if (am != null) {
                am.getMemoryInfo(memInfo)
                true
            } else {
                false
            }
        }.getOrDefault(false)

        val totalMemBytes = if (hasMemInfo) memInfo.totalMem.coerceAtLeast(0L) else 0L
        val availMemBytes = if (hasMemInfo) memInfo.availMem.coerceAtLeast(0L) else 0L
        val isLowRamDevice = runCatching { am?.isLowRamDevice ?: false }.getOrDefault(false)
        val cpuCoreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val socModel = readSocModel()
        val supportedAbis = Build.SUPPORTED_ABIS?.toList().orEmpty()

        return classify(
            totalMemBytes = totalMemBytes,
            availMemBytes = availMemBytes,
            isLowRamDevice = isLowRamDevice,
            cpuCoreCount = cpuCoreCount,
            socModel = socModel,
            supportedAbis = supportedAbis,
        )
    }

    fun currentAvailableMemBytes(context: Context): Long = runCatching {
        val am = context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val info = ActivityManager.MemoryInfo()
        if (am != null) {
            am.getMemoryInfo(info)
            info.availMem.coerceAtLeast(0L)
        } else {
            0L
        }
    }.getOrDefault(0L)

    fun classify(
        totalMemBytes: Long,
        availMemBytes: Long,
        isLowRamDevice: Boolean,
        cpuCoreCount: Int,
        socModel: String,
        supportedAbis: List<String>,
    ): DeviceCapabilities {
        val safeTotalMem = totalMemBytes.coerceAtLeast(0L)
        val safeAvailMem = availMemBytes.coerceAtLeast(0L)
        val safeCores = cpuCoreCount.coerceAtLeast(1)
        val normalizedSoc = socModel.trim()
        val isArm64 = supportedAbis.any { it.equals("arm64-v8a", ignoreCase = true) }
        val flagshipSoc = isFlagshipSoc(normalizedSoc)
        val lowEndSoc = isKnownLowEndSoc(normalizedSoc)

        val isTier1 = !isLowRamDevice &&
            safeTotalMem >= TIER1_MIN_TOTAL_MEM_BYTES &&
            safeCores >= 8 &&
            isArm64 &&
            (flagshipSoc || !lowEndSoc)

        val isTier2 = !isTier1 &&
            !isLowRamDevice &&
            safeTotalMem >= TIER2_MIN_TOTAL_MEM_BYTES

        return when {
            isTier1 -> DeviceCapabilities(
                tier = DeviceTier.ULTRA_FLAGSHIP,
                totalMemBytes = safeTotalMem,
                availMemBytes = safeAvailMem,
                isLowRamDevice = false,
                cpuCoreCount = safeCores,
                socModel = normalizedSoc,
                supportedAbis = supportedAbis,
                isArm64 = isArm64,
                isFlagshipSoc = flagshipSoc,
                recommendedAsrModel = WhisperModelVariant.LARGE_V3_TURBO,
                recommendedThreads = (safeCores - 2).coerceIn(4, 6),
                defaultCleanupLlmEnabled = true,
                allowedCleanupModels = CleanupLlmModel.entries,
                defaultCleanupModel = CleanupLlmModel.QWEN25_3B_Q4_K_M,
            )

            isTier2 -> DeviceCapabilities(
                tier = DeviceTier.MID_RANGE,
                totalMemBytes = safeTotalMem,
                availMemBytes = safeAvailMem,
                isLowRamDevice = false,
                cpuCoreCount = safeCores,
                socModel = normalizedSoc,
                supportedAbis = supportedAbis,
                isArm64 = isArm64,
                isFlagshipSoc = flagshipSoc,
                recommendedAsrModel = WhisperModelVariant.SMALL,
                recommendedThreads = safeCores.coerceAtMost(4).coerceAtLeast(2),
                defaultCleanupLlmEnabled = false,
                allowedCleanupModels = CleanupLlmModel.entries.filter {
                    it.minTier != DeviceTier.ULTRA_FLAGSHIP
                },
                defaultCleanupModel = CleanupLlmModel.QWEN3_1_7B_Q4_K_M,
            )

            else -> DeviceCapabilities(
                tier = DeviceTier.ENTRY_LOW_RAM,
                totalMemBytes = safeTotalMem,
                availMemBytes = safeAvailMem,
                isLowRamDevice = isLowRamDevice,
                cpuCoreCount = safeCores,
                socModel = normalizedSoc,
                supportedAbis = supportedAbis,
                isArm64 = isArm64,
                isFlagshipSoc = flagshipSoc,
                recommendedAsrModel = WhisperModelVariant.BASE,
                recommendedThreads = if (isLowRamDevice || safeTotalMem < ENTRY_STRICT_TWO_THREAD_MEM_BYTES) {
                    2
                } else {
                    (safeCores / 2).coerceIn(2, 4)
                },
                defaultCleanupLlmEnabled = false,
                allowedCleanupModels = emptyList(),
                defaultCleanupModel = null,
            )
        }
    }

    internal fun isFlagshipSoc(socModel: String): Boolean =
        socModel.isNotBlank() && FLAGSHIP_SOC_REGEX.containsMatchIn(socModel)

    internal fun isKnownLowEndSoc(socModel: String): Boolean =
        socModel.isNotBlank() && LOW_END_SOC_REGEX.containsMatchIn(socModel)

    private fun readSocModel(): String {
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { Build.SOC_MODEL }.getOrNull().orEmpty().trim()
        } else {
            ""
        }
        if (primary.isNotEmpty() && !primary.equals("unknown", ignoreCase = true)) {
            return primary
        }
        val hardware = runCatching { Build.HARDWARE }.getOrNull().orEmpty().trim()
        if (hardware.isNotEmpty() && !hardware.equals("unknown", ignoreCase = true)) {
            return hardware
        }
        val board = runCatching { Build.BOARD }.getOrNull().orEmpty().trim()
        return if (board.equals("unknown", ignoreCase = true)) "" else board
    }
}
