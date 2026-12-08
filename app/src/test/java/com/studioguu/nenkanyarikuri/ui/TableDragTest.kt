package com.studioguu.nenkanyarikuri.ui

import com.studioguu.nenkanyarikuri.ui.year.isTableDrag
import com.studioguu.nenkanyarikuri.ui.year.snapToColumn
import com.studioguu.nenkanyarikuri.ui.year.tableColumns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun wholeColumnsFillTheWidthAndTheTableRestsOnTheirEdges() {
        // 411dp and 800dp at one pixel a dp: three and seven months in view, none cut.
        for ((width, count) in listOf(411 to 3, 800 to 7, 320 to 2)) {
            val columns = tableColumns(width, 112, 92)
            assertEquals(width, columns.name + columns.cell * count)
            assertTrue(columns.name >= 112 && columns.cell >= 92)
            // Twelve months and the total: the far end is an edge too.
            val max = columns.cell * 13 - (width - columns.name)
            assertEquals(0, max % columns.cell)
        }
        assertEquals(0, snapToColumn(40f, 100, 1_000))
        assertEquals(100, snapToColumn(60f, 100, 1_000))
        assertEquals(300, snapToColumn(262f, 100, 1_000))
        assertEquals(1_000, snapToColumn(4_000f, 100, 1_000))
        assertEquals(0, snapToColumn(-50f, 100, 1_000))
    }
}
