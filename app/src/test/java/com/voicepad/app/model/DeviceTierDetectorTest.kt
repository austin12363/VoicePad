package com.voicepad.app.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceTierDetectorTest {

    @Test
    fun dimensity8400With12GbClassifiesAsTier1UltraFlagship() {
        val caps = DeviceTierDetector.classify(
            totalMemBytes = 11_400_000_000L, // typical usable totalMem on 12 GB phone
            availMemBytes = 5_800_000_000L,
            isLowRamDevice = false,
            cpuCoreCount = 8,
            socModel = "MT6899",
            supportedAbis = listOf("arm64-v8a", "armeabi-v7a"),
        )

        assertEquals(DeviceTier.ULTRA_FLAGSHIP, caps.tier)
        assertTrue(caps.isFlagshipSoc)
        assertTrue(caps.isArm64)
        assertEquals(WhisperModelVariant.LARGE_V3_TURBO, caps.recommendedAsrModel)
        assertEquals(6, caps.recommendedThreads)
        assertTrue(caps.recommendedThreads in 4..6)
        assertTrue(caps.defaultCleanupLlmEnabled)
        assertTrue(caps.isCleanupLlmSupported)
        assertEquals(CleanupLlmModel.entries, caps.allowedCleanupModels)
        assertEquals(CleanupLlmModel.QWEN25_3B_Q4_K_M, caps.defaultCleanupModel)

        assertEquals(ModelHeadroomStatus.RECOMMENDED, caps.headroomFor(WhisperModelVariant.LARGE_V3_TURBO))
        assertEquals(ModelHeadroomStatus.SAFE, caps.headroomFor(WhisperModelVariant.SMALL))
        assertEquals(ModelHeadroomStatus.SAFE, caps.headroomFor(WhisperModelVariant.BASE))
        assertNull(caps.warningMessageFor(WhisperModelVariant.LARGE_V3_TURBO))
    }

    @Test
    fun snapdragon8EliteAndUnknown12GbArm64ClassifyAsTier1() {
        val sd8Elite = DeviceTierDetector.classify(
            totalMemBytes = 11_200_000_000L,
            availMemBytes = 6_000_000_000L,
            isLowRamDevice = false,
            cpuCoreCount = 8,
            socModel = "SM8750",
            supportedAbis = listOf("arm64-v8a"),
        )
        assertEquals(DeviceTier.ULTRA_FLAGSHIP, sd8Elite.tier)
        assertTrue(sd8Elite.isFlagshipSoc)
        assertEquals(6, sd8Elite.recommendedThreads)

        val unknown12Gb = DeviceTierDetector.classify(
            totalMemBytes = 10_500_000_000L,
            availMemBytes = 4_900_000_000L,
            isLowRamDevice = false,
            cpuCoreCount = 8,
            socModel = "",
            supportedAbis = listOf("arm64-v8a"),
        )
        assertEquals(DeviceTier.ULTRA_FLAGSHIP, unknown12Gb.tier)
        assertFalse(unknown12Gb.isFlagshipSoc)
        assertEquals(WhisperModelVariant.LARGE_V3_TURBO, unknown12Gb.recommendedAsrModel)
    }

    @Test
    fun tenGbDeviceWithLowEndSocFallsBackToMidRange() {
        val caps = DeviceTierDetector.classify(
            totalMemBytes = 10_200_000_000L,
            availMemBytes = 4_500_000_000L,
            isLowRamDevice = false,
            cpuCoreCount = 8,
            socModel = "Helio G99",
            supportedAbis = listOf("arm64-v8a"),
        )
        assertEquals(DeviceTier.MID_RANGE, caps.tier)
        assertEquals(WhisperModelVariant.SMALL, caps.recommendedAsrModel)
    }

    @Test
    fun midRange6GbAnd8GbClassifyAsTier2WithLightweightCleanupOnly() {
        for (totalMem in listOf(6_000_000_000L, 7_600_000_000L, 9_900_000_000L)) {
            val caps = DeviceTierDetector.classify(
                totalMemBytes = totalMem,
                availMemBytes = 3_200_000_000L,
                isLowRamDevice = false,
                cpuCoreCount = 8,
                socModel = "SM7550",
                supportedAbis = listOf("arm64-v8a"),
            )
            assertEquals(DeviceTier.MID_RANGE, caps.tier)
            assertEquals(WhisperModelVariant.SMALL, caps.recommendedAsrModel)
            assertEquals(4, caps.recommendedThreads)
            assertFalse(caps.defaultCleanupLlmEnabled)
            assertTrue(caps.isCleanupLlmSupported)
            assertEquals(
                listOf(CleanupLlmModel.QWEN3_1_7B_Q4_K_M, CleanupLlmModel.QWEN25_1_5B_Q4_K_M),
                caps.allowedCleanupModels,
            )
            assertEquals(CleanupLlmModel.QWEN3_1_7B_Q4_K_M, caps.defaultCleanupModel)
            assertEquals(ModelHeadroomStatus.SAFE, caps.headroomFor(WhisperModelVariant.BASE))
            assertEquals(ModelHeadroomStatus.RECOMMENDED, caps.headroomFor(WhisperModelVariant.SMALL))
            assertEquals(ModelHeadroomStatus.EXCEEDS_HEADROOM, caps.headroomFor(WhisperModelVariant.LARGE_V3_TURBO))
            assertNotNull(caps.warningMessageFor(WhisperModelVariant.LARGE_V3_TURBO))
        }
    }

    @Test
    fun entryAndLowRamDevicesClassifyAsTier3WithCleanupDisabled() {
        val phone4Gb = DeviceTierDetector.classify(
            totalMemBytes = 3_700_000_000L,
            availMemBytes = 1_200_000_000L,
            isLowRamDevice = false,
            cpuCoreCount = 8,
            socModel = "MT6769",
            supportedAbis = listOf("arm64-v8a"),
        )
        assertEquals(DeviceTier.ENTRY_LOW_RAM, phone4Gb.tier)
        assertEquals(WhisperModelVariant.BASE, phone4Gb.recommendedAsrModel)
        assertEquals(2, phone4Gb.recommendedThreads)
        assertFalse(phone4Gb.isCleanupLlmSupported)
        assertTrue(phone4Gb.allowedCleanupModels.isEmpty())
        assertNull(phone4Gb.defaultCleanupModel)
        assertEquals(ModelHeadroomStatus.EXCEEDS_HEADROOM, phone4Gb.headroomFor(WhisperModelVariant.SMALL))
        assertEquals(ModelHeadroomStatus.HIGH_OOM_RISK, phone4Gb.headroomFor(WhisperModelVariant.LARGE_V3_TURBO))
        assertNotNull(phone4Gb.warningMessageFor(WhisperModelVariant.LARGE_V3_TURBO))

        val phone5_5Gb = DeviceTierDetector.classify(
            totalMemBytes = 5_500_000_000L,
            availMemBytes = 2_100_000_000L,
            isLowRamDevice = false,
            cpuCoreCount = 8,
            socModel = "SM6375",
            supportedAbis = listOf("arm64-v8a"),
        )
        assertEquals(DeviceTier.ENTRY_LOW_RAM, phone5_5Gb.tier)
        assertEquals(4, phone5_5Gb.recommendedThreads)
        assertEquals(ModelHeadroomStatus.SAFE, phone5_5Gb.headroomFor(WhisperModelVariant.SMALL))

        val lowRamFlag6Gb = DeviceTierDetector.classify(
            totalMemBytes = 6_400_000_000L,
            availMemBytes = 2_800_000_000L,
            isLowRamDevice = true,
            cpuCoreCount = 8,
            socModel = "",
            supportedAbis = listOf("arm64-v8a"),
        )
        assertEquals(DeviceTier.ENTRY_LOW_RAM, lowRamFlag6Gb.tier)
        assertEquals(2, lowRamFlag6Gb.recommendedThreads)
        assertFalse(lowRamFlag6Gb.isCleanupLlmSupported)
    }

    @Test
    fun formattedSummaryAndDimensityStringDetectionWorkCleanly() {
        assertTrue(DeviceTierDetector.isFlagshipSoc("MediaTek Dimensity 8400-Ultra"))
        assertTrue(DeviceTierDetector.isFlagshipSoc("Snapdragon 8 Gen 3"))
        assertTrue(DeviceTierDetector.isFlagshipSoc("Tensor G4"))
        assertFalse(DeviceTierDetector.isFlagshipSoc("Snapdragon 695"))

        val caps = DeviceTierDetector.classify(
            totalMemBytes = 11_400_000_000L,
            availMemBytes = 5_500_000_000L,
            isLowRamDevice = false,
            cpuCoreCount = 8,
            socModel = "MT6899",
            supportedAbis = listOf("arm64-v8a"),
        )
        assertEquals("11.4 GB RAM", caps.formattedRamLabel())
        assertEquals("11.4 GB RAM · MT6899 · 8 cores · 6 threads", caps.formattedSummary())
    }
}
