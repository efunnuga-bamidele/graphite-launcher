package dev.graphite.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ReorderTest {
    private val abcd = listOf("a", "b", "c", "d")

    @Test
    fun moveForwardAndBack() {
        assertEquals(listOf("b", "c", "a", "d"), Reorder.move(abcd, 0, 2))
        assertEquals(listOf("d", "a", "b", "c"), Reorder.move(abcd, 3, 0))
    }

    @Test
    fun moveOutOfRangeChangesNothing() {
        assertSame(abcd, Reorder.move(abcd, 1, 1))
        assertSame(abcd, Reorder.move(abcd, -1, 2))
        assertSame(abcd, Reorder.move(abcd, 0, 4))
    }

    @Test
    fun moveKeyLandsOnTheAnchorsPlace() {
        assertEquals(listOf("b", "c", "a", "d"), Reorder.moveKey(abcd, "a", "c"))
        assertEquals(listOf("a", "d", "b", "c"), Reorder.moveKey(abcd, "d", "b"))
        assertSame(abcd, Reorder.moveKey(abcd, "x", "b"))
        assertSame(abcd, Reorder.moveKey(abcd, "a", "x"))
    }

    @Test
    fun previewMatchesTheRealMove() {
        for (from in abcd.indices) for (to in abcd.indices) {
            val moved = Reorder.move(abcd, from, to)
            abcd.forEachIndexed { index, item ->
                assertEquals("from=$from to=$to item=$item", moved.indexOf(item), Reorder.previewIndex(index, from, to))
            }
        }
    }

    @Test
    fun previewWithoutADragLeavesEverythingInPlace() {
        assertEquals(2, Reorder.previewIndex(2, -1, -1))
    }

    @Test
    fun nearestPicksTheClosestCentre() {
        val centres = listOf(0f to 0f, 100f to 0f, 0f to 100f)
        assertEquals(1, Reorder.nearest(80f, 10f, centres))
        assertEquals(2, Reorder.nearest(10f, 70f, centres))
        assertEquals(-1, Reorder.nearest(0f, 0f, emptyList()))
    }
}
