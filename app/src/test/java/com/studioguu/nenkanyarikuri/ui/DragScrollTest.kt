package com.studioguu.nenkanyarikuri.ui

import com.studioguu.nenkanyarikuri.ui.common.autoScrollStep
import org.junit.Assert.assertEquals
import org.junit.Test

class DragScrollTest {
    private fun step(y: Float) = autoScrollStep(y, top = 100f, bottom = 1100f, edge = 100f, max = 20f)

    @Test
    fun onlyTheEdgesScroll() {
        assertEquals(0f, step(600f))
        assertEquals(0f, step(200f))
        assertEquals(0f, step(1000f))
        assertEquals(-10f, step(150f))
        assertEquals(10f, step(1050f))
    }

    @Test
    fun beyondThePageScrollsAtFullSpeed() {
        assertEquals(-20f, step(0f))
        assertEquals(20f, step(1500f))
    }

    @Test
    fun aLowPageKeepsAStillMiddle() {
        assertEquals(0f, autoScrollStep(75f, 0f, 150f, 100f, 20f))
        assertEquals(0f, autoScrollStep(5f, 0f, 0f, 100f, 20f))
    }
}
