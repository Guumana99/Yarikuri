package com.studioguu.nenkanyarikuri.ui

import com.studioguu.nenkanyarikuri.ui.year.isTableDrag
import org.junit.Assert.assertEquals
import org.junit.Test

class TableDragTest {
    @Test
    fun sidewaysAndSlantingMovesAreTakenAndSteepOnesLeftToTheList() {
        assertEquals(true, isTableDrag(30f, 0f))
        assertEquals(true, isTableDrag(-30f, 30f))
        // A slant 45° or flatter is the table's, also when the first movement leans down.
        assertEquals(true, isTableDrag(20f, -30f))
        // An ordinary vertical scroll with a little drift of the thumb stays a vertical scroll.
        assertEquals(false, isTableDrag(5f, 40f))
        assertEquals(false, isTableDrag(-10f, 40f))
    }
}
