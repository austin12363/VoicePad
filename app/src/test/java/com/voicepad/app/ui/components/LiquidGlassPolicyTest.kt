package com.voicepad.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class LiquidGlassPolicyTest {

    @Test
    fun api33AndAboveUsesFullRefractionWhenNoFallbackFlagsAreSet() {
        assertEquals(
            LiquidGlassRenderTier.FULL_REFRACTION,
            resolveLiquidGlassTier(
                sdkInt = 33,
                reduceTransparency = false,
                reducedMotion = false,
                isLowRamDevice = false,
                isPowerSaveMode = false,
            ),
        )
        assertEquals(
            LiquidGlassRenderTier.FULL_REFRACTION,
            resolveLiquidGlassTier(
                sdkInt = 36,
                reduceTransparency = false,
                reducedMotion = false,
                isLowRamDevice = false,
                isPowerSaveMode = false,
            ),
        )
    }

    @Test
    fun api31And32UseBlurOnlyTier() {
        assertEquals(
            LiquidGlassRenderTier.BLUR_ONLY,
            resolveLiquidGlassTier(
                sdkInt = 31,
                reduceTransparency = false,
                reducedMotion = false,
                isLowRamDevice = false,
                isPowerSaveMode = false,
            ),
        )
        assertEquals(
            LiquidGlassRenderTier.BLUR_ONLY,
            resolveLiquidGlassTier(
                sdkInt = 32,
                reduceTransparency = false,
                reducedMotion = false,
                isLowRamDevice = false,
                isPowerSaveMode = false,
            ),
        )
    }

    @Test
    fun preApi31FallsBackToSolid() {
        assertEquals(
            LiquidGlassRenderTier.SOLID_FALLBACK,
            resolveLiquidGlassTier(
                sdkInt = 29,
                reduceTransparency = false,
                reducedMotion = false,
                isLowRamDevice = false,
                isPowerSaveMode = false,
            ),
        )
        assertEquals(
            LiquidGlassRenderTier.SOLID_FALLBACK,
            resolveLiquidGlassTier(
                sdkInt = 30,
                reduceTransparency = false,
                reducedMotion = false,
                isLowRamDevice = false,
                isPowerSaveMode = false,
            ),
        )
    }

    @Test
    fun accessibilityAndResourceFlagsForceSolidFallback() {
        assertEquals(
            LiquidGlassRenderTier.SOLID_FALLBACK,
            resolveLiquidGlassTier(
                sdkInt = 36,
                reduceTransparency = true,
                reducedMotion = false,
                isLowRamDevice = false,
                isPowerSaveMode = false,
            ),
        )
        assertEquals(
            LiquidGlassRenderTier.SOLID_FALLBACK,
            resolveLiquidGlassTier(
                sdkInt = 36,
                reduceTransparency = false,
                reducedMotion = true,
                isLowRamDevice = false,
                isPowerSaveMode = false,
            ),
        )
        assertEquals(
            LiquidGlassRenderTier.SOLID_FALLBACK,
            resolveLiquidGlassTier(
                sdkInt = 36,
                reduceTransparency = false,
                reducedMotion = false,
                isLowRamDevice = true,
                isPowerSaveMode = false,
            ),
        )
        assertEquals(
            LiquidGlassRenderTier.SOLID_FALLBACK,
            resolveLiquidGlassTier(
                sdkInt = 36,
                reduceTransparency = false,
                reducedMotion = false,
                isLowRamDevice = false,
                isPowerSaveMode = true,
            ),
        )
    }
}
