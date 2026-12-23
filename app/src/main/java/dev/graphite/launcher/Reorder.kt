package dev.graphite.launcher

/** List arithmetic behind drag-and-drop reordering. No Android types, so it can be unit tested. */
object Reorder {
    /** [list] with the item at [from] moved to sit at index [to]. Out-of-range moves return [list]. */
    fun <T> move(list: List<T>, from: Int, to: Int): List<T> {
        if (from == to || from !in list.indices || to !in list.indices) return list
        return list.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** [keys] with [key] moved to the place [anchor] holds now. Unknown keys return [keys]. */
    fun moveKey(keys: List<String>, key: String, anchor: String): List<String> =
        move(keys, keys.indexOf(key), keys.indexOf(anchor))

    /**
     * Where the item at [index] would end up if the item at [from] were dropped at [to].
     * Used to slide the other icons out of the way while a drag is in progress.
     */
    fun previewIndex(index: Int, from: Int, to: Int): Int = when {
        from < 0 || to < 0 -> index
        index == from -> to
        from < to && index in (from + 1)..to -> index - 1
        to < from && index in to until from -> index + 1
        else -> index
    }

    /** Index of the centre in [centres] (x, y pairs) closest to the point, or -1 for an empty list. */
    fun nearest(x: Float, y: Float, centres: List<Pair<Float, Float>>): Int {
        var best = -1
        var bestDistance = Float.MAX_VALUE
        centres.forEachIndexed { i, (cx, cy) ->
            val d = (cx - x) * (cx - x) + (cy - y) * (cy - y)
            if (d < bestDistance) {
                bestDistance = d
                best = i
            }
        }
        return best
    }
}
