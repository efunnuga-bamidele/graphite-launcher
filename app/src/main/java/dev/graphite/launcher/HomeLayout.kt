package dev.graphite.launcher

/** Sizing rules for the home screen and drawer grids. Plain numbers in dp, so they can be unit tested. */
object HomeLayout {
    const val MIN_COLUMNS = 4
    const val MAX_COLUMNS = 6

    /** The most rows of pinned apps the home screen will ever show. */
    const val PINNED_ROWS = 6

    /** Padding above and below the icon inside one app cell. */
    private const val CELL_PADDING = 16

    /** Gap plus one line of label text under an icon. */
    private const val LABEL = 22

    /** A section title ("Pinned") with the gap that follows its rows. */
    private const val SECTION = 30

    /** Six across leaves about 65dp per cell on a phone, so the largest size is trimmed to keep a gap. */
    private const val DENSE_ICON_MAX = 50

    fun iconDp(size: IconSize, columns: Int): Int =
        if (columns >= MAX_COLUMNS) minOf(size.dp, DENSE_ICON_MAX) else size.dp

    fun rowDp(iconDp: Int, labels: Boolean): Int = iconDp + CELL_PADDING + if (labels) LABEL else 0

    /**
     * How many pinned rows fit in [availableDp] of height, after the suggested row if it is shown.
     * Never more than [wanted]; at least one when anything is pinned, so a pin is never invisible.
     */
    fun pinnedRows(availableDp: Int, rowDp: Int, suggestedShown: Boolean, wanted: Int): Int {
        if (wanted <= 0) return 0
        val suggested = if (suggestedShown) SECTION + rowDp else 0
        val fit = (availableDp - suggested - SECTION) / rowDp
        return fit.coerceIn(1, minOf(wanted, PINNED_ROWS))
    }
}
