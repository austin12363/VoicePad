package com.voicepad.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PredictiveBackPhysicsTest {

    @Test
    fun directionSignMatchesSwipeEdge() {
        assertEquals(1f, PredictiveBackPhysics.directionSign(PredictiveBackPhysics.EDGE_LEFT), 0.0001f)
        assertEquals(-1f, PredictiveBackPhysics.directionSign(PredictiveBackPhysics.EDGE_RIGHT), 0.0001f)
        assertEquals(1f, PredictiveBackPhysics.directionSign(PredictiveBackPhysics.EDGE_NONE), 0.0001f)
    }

    @Test
    fun oppositePivotXAnchorsOppositeEdge() {
        assertEquals(0.85f, PredictiveBackPhysics.oppositePivotX(PredictiveBackPhysics.EDGE_LEFT), 0.0001f)
        assertEquals(0.15f, PredictiveBackPhysics.oppositePivotX(PredictiveBackPhysics.EDGE_RIGHT), 0.0001f)
        assertEquals(0.85f, PredictiveBackPhysics.oppositePivotX(PredictiveBackPhysics.EDGE_NONE), 0.0001f)
    }

    @Test
    fun scaleForProgressClampsSafely() {
        assertEquals(1f, PredictiveBackPhysics.scaleForProgress(-0.2f, maxShrink = 0.08f), 0.0001f)
        assertEquals(1f, PredictiveBackPhysics.scaleForProgress(0f, maxShrink = 0.08f), 0.0001f)
        assertEquals(0.96f, PredictiveBackPhysics.scaleForProgress(0.5f, maxShrink = 0.08f), 0.0001f)
        assertEquals(0.92f, PredictiveBackPhysics.scaleForProgress(1f, maxShrink = 0.08f), 0.0001f)
        assertEquals(0.92f, PredictiveBackPhysics.scaleForProgress(1.5f, maxShrink = 0.08f), 0.0001f)
    }

    @Test
    fun translationXIsSymmetricAcrossEdges() {
        val left = PredictiveBackPhysics.translationXForProgress(0.5f, PredictiveBackPhysics.EDGE_LEFT, 24f)
        val right = PredictiveBackPhysics.translationXForProgress(0.5f, PredictiveBackPhysics.EDGE_RIGHT, 24f)
        assertEquals(12f, left, 0.0001f)
        assertEquals(-12f, right, 0.0001f)
        assertEquals(24f, PredictiveBackPhysics.translationXForProgress(2f, PredictiveBackPhysics.EDGE_LEFT, 24f), 0.0001f)
        assertEquals(0f, PredictiveBackPhysics.translationXForProgress(-1f, PredictiveBackPhysics.EDGE_RIGHT, 24f), 0.0001f)
    }

    @Test
    fun blockedResistanceIsMonotonicEaseOutAndSymmetric() {
        val r0 = PredictiveBackPhysics.blockedResistancePx(0f, PredictiveBackPhysics.EDGE_LEFT, 10f)
        val rQuarter = PredictiveBackPhysics.blockedResistancePx(0.25f, PredictiveBackPhysics.EDGE_LEFT, 10f)
        val rHalf = PredictiveBackPhysics.blockedResistancePx(0.5f, PredictiveBackPhysics.EDGE_LEFT, 10f)
        val rOne = PredictiveBackPhysics.blockedResistancePx(1f, PredictiveBackPhysics.EDGE_LEFT, 10f)
        val rOver = PredictiveBackPhysics.blockedResistancePx(1.8f, PredictiveBackPhysics.EDGE_LEFT, 10f)
        val rRight = PredictiveBackPhysics.blockedResistancePx(0.5f, PredictiveBackPhysics.EDGE_RIGHT, 10f)

        assertEquals(0f, r0, 0.0001f)
        assertEquals(4.375f, rQuarter, 0.0001f)
        assertEquals(7.5f, rHalf, 0.0001f)
        assertEquals(10f, rOne, 0.0001f)
        assertEquals(10f, rOver, 0.0001f)
        assertEquals(-rHalf, rRight, 0.0001f)
        // Ease-out: first half gains more resistance than second half.
        assertTrue((rHalf - r0) > (rOne - rHalf))
    }
}
