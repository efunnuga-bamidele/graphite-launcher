package dev.graphite.launcher

/** One widget placed on the home screen. [provider] is a flattened component name. */
data class WidgetEntry(val id: Int, val provider: String, val rows: Int)

/** Sizing and storage rules for home-screen widgets. No Android types, so it can be unit tested. */
object WidgetLayout {
    const val MIN_ROWS = 1
    const val MAX_ROWS = 6

    /** Height of one widget row. */
    const val ROW_DP = 64

    /** Space between two widgets. */
    const val GAP_DP = 10

    /** Widgets may claim at most this share of the space between the clock and the search bar. */
    private const val MAX_SHARE = 0.6f

    fun heightDp(rows: Int): Int = rows.coerceIn(MIN_ROWS, MAX_ROWS) * ROW_DP

    /** Rows needed for a widget whose own minimum height is [minHeightDp]. */
    fun defaultRows(minHeightDp: Int): Int =
        ((minHeightDp + ROW_DP - 1) / ROW_DP).coerceIn(MIN_ROWS, MAX_ROWS)

    fun resized(entry: WidgetEntry, delta: Int): WidgetEntry =
        entry.copy(rows = (entry.rows + delta).coerceIn(MIN_ROWS, MAX_ROWS))

    /**
     * Height the widgets reserve out of [availableDp], used to work out how many rows of apps
     * still fit. Taller stacks scroll inside this height instead of pushing the apps away.
     */
    fun reservedDp(rows: List<Int>, availableDp: Int): Int {
        if (rows.isEmpty()) return 0
        val wanted = rows.sumOf { heightDp(it) } + GAP_DP * rows.size
        return minOf(wanted, (availableDp * MAX_SHARE).toInt()).coerceAtLeast(0)
    }

    /** One widget per line as `id|rows|provider`. The provider goes last because it is free text. */
    fun encode(widgets: List<WidgetEntry>): String =
        widgets.joinToString("\n") { "${it.id}|${it.rows}|${it.provider}" }

    /** Reads [encode]'s format, skipping any line that does not parse. */
    fun decode(text: String): List<WidgetEntry> = text.lineSequence().mapNotNull { line ->
        val parts = line.split("|", limit = 3)
        val id = parts.getOrNull(0)?.toIntOrNull()
        val rows = parts.getOrNull(1)?.toIntOrNull()
        val provider = parts.getOrNull(2)
        if (id == null || rows == null || provider.isNullOrEmpty()) null
        else WidgetEntry(id, provider, rows.coerceIn(MIN_ROWS, MAX_ROWS))
    }.distinctBy { it.id }.toList()
}
