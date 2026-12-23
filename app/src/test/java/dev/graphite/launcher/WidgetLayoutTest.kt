package dev.graphite.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetLayoutTest {
    private val clock = WidgetEntry(7, "com.example/.ClockWidget", 2)
    private val notes = WidgetEntry(9, "com.example.notes/com.example.notes.Big|Widget", 4)

    @Test
    fun defaultRowsRoundUpToWholeRows() {
        assertEquals(1, WidgetLayout.defaultRows(0))
        assertEquals(1, WidgetLayout.defaultRows(64))
        assertEquals(2, WidgetLayout.defaultRows(65))
        assertEquals(WidgetLayout.MAX_ROWS, WidgetLayout.defaultRows(5000))
    }

    @Test
    fun resizeStaysInsideTheLimits() {
        assertEquals(3, WidgetLayout.resized(clock, 1).rows)
        assertEquals(1, WidgetLayout.resized(clock, -5).rows)
        assertEquals(WidgetLayout.MAX_ROWS, WidgetLayout.resized(notes, 9).rows)
    }

    @Test
    fun reservedHeightIsCappedSoAppsKeepSomeRoom() {
        assertEquals(0, WidgetLayout.reservedDp(emptyList(), 600))
        // Two rows: 128dp plus one 10dp gap.
        assertEquals(138, WidgetLayout.reservedDp(listOf(2), 600))
        // Twelve rows would need 788dp; the cap is 60% of 600.
        assertEquals(360, WidgetLayout.reservedDp(listOf(6, 6), 600))
    }

    @Test
    fun encodeAndDecodeRoundTrip() {
        val widgets = listOf(clock, notes)
        assertEquals(widgets, WidgetLayout.decode(WidgetLayout.encode(widgets)))
        assertEquals(emptyList<WidgetEntry>(), WidgetLayout.decode(WidgetLayout.encode(emptyList())))
    }

    @Test
    fun decodeSkipsBrokenLinesAndRepeatedIds() {
        val text = "7|2|com.example/.ClockWidget\nnonsense\n8|x|a/b\n7|3|other/.W\n9|99|a/.B"
        assertEquals(
            listOf(clock, WidgetEntry(9, "a/.B", WidgetLayout.MAX_ROWS)),
            WidgetLayout.decode(text),
        )
    }
}
