package dev.graphite.launcher

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeLayoutTest {
    @Test
    fun iconSizeIsTrimmedOnlyOnTheDensestGrid() {
        assertEquals(56, HomeLayout.iconDp(IconSize.LARGE, 4))
        assertEquals(56, HomeLayout.iconDp(IconSize.LARGE, 5))
        assertEquals(50, HomeLayout.iconDp(IconSize.LARGE, 6))
        assertEquals(44, HomeLayout.iconDp(IconSize.SMALL, 6))
    }

    @Test
    fun rowHeightCountsTheLabel() {
        assertEquals(64, HomeLayout.rowDp(48, labels = false))
        assertEquals(86, HomeLayout.rowDp(48, labels = true))
    }

    @Test
    fun pinnedRowsFillTheSpaceThatIsLeft() {
        // 500dp: 30 for the heading leaves 470, which holds five 86dp rows.
        assertEquals(5, HomeLayout.pinnedRows(500, 86, suggestedShown = false, wanted = 6))
        // The suggested row and its heading take 116dp of that.
        assertEquals(4, HomeLayout.pinnedRows(500, 86, suggestedShown = true, wanted = 6))
    }

    @Test
    fun pinnedRowsNeverExceedWhatIsWantedOrTheCap() {
        assertEquals(2, HomeLayout.pinnedRows(2000, 86, suggestedShown = false, wanted = 2))
        assertEquals(HomeLayout.PINNED_ROWS, HomeLayout.pinnedRows(2000, 86, suggestedShown = false, wanted = 9))
    }

    @Test
    fun pinnedRowsKeepOneRowWhenSpaceIsTight() {
        assertEquals(1, HomeLayout.pinnedRows(40, 86, suggestedShown = true, wanted = 3))
        assertEquals(0, HomeLayout.pinnedRows(40, 86, suggestedShown = true, wanted = 0))
    }
}
