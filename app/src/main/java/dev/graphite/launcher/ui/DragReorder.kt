package dev.graphite.launcher.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import dev.graphite.launcher.Reorder

/** The two places on the home screen where apps can be dragged into a new order. */
enum class Zone { PINNED, DOCK }

/** Tells an app tile which slot it fills, so it can take part in dragging. */
class DragSlot(val state: DragReorder, val zone: Zone, val index: Int, val keys: List<String>)

/**
 * One drag-and-drop gesture at a time, within a single [Zone].
 *
 * Nothing is reordered while the finger is down: the dragged icon follows the finger and the
 * others slide to where they would land. The new order is saved once, on release, so the tile
 * that owns the gesture is never recomposed away mid-drag.
 */
@Stable
class DragReorder(private val onDrop: (zone: Zone, key: String, anchorKey: String) -> Unit) {
    var zone by mutableStateOf<Zone?>(null)
        private set
    var from by mutableIntStateOf(-1)
        private set
    var to by mutableIntStateOf(-1)
        private set

    /** How far the finger has travelled since the drag began. */
    var offset by mutableStateOf(Offset.Zero)
        private set

    /** Movement below this is treated as a plain long-press, which opens the app menu. */
    var slopPx = 24f

    private val slots = mapOf(
        Zone.PINNED to mutableStateMapOf<Int, Rect>(),
        Zone.DOCK to mutableStateMapOf<Int, Rect>(),
    )
    private var keys: List<String> = emptyList()
    private var moved = false

    val active: Boolean get() = zone != null

    fun isDragged(zone: Zone, index: Int): Boolean = this.zone == zone && from == index

    /** Records where the tile at [index] sits on screen. Called on every layout pass. */
    fun place(zone: Zone, index: Int, bounds: Rect) {
        val map = slots.getValue(zone)
        if (map[index] != bounds) map[index] = bounds
    }

    fun start(zone: Zone, index: Int, keys: List<String>) {
        if (index !in keys.indices) return
        this.keys = keys
        this.zone = zone
        from = index
        to = index
        offset = Offset.Zero
        moved = false
    }

    /** Returns true when the icon under the finger has moved over a different slot. */
    fun drag(delta: Offset): Boolean {
        val zone = this.zone ?: return false
        offset += delta
        if (!moved && offset.getDistance() > slopPx) moved = true
        val map = slots.getValue(zone)
        val start = map[from] ?: return false
        val centres = keys.indices.map { i ->
            // A slot that has not been measured is pushed far away so it can never win.
            map[i]?.center?.let { it.x to it.y } ?: (Float.MAX_VALUE / 4 to Float.MAX_VALUE / 4)
        }
        val point = start.center + offset
        val target = Reorder.nearest(point.x, point.y, centres)
        if (target < 0 || target == to) return false
        to = target
        return true
    }

    /**
     * Ends the gesture. Returns false when the finger never really moved, which the caller
     * treats as a long-press.
     */
    fun finish(): Boolean {
        val zone = this.zone
        val wasMoved = moved
        val key = keys.getOrNull(from)
        val anchor = keys.getOrNull(to)
        val changed = from != to
        cancel()
        if (zone != null && wasMoved && changed && key != null && anchor != null) onDrop(zone, key, anchor)
        return wasMoved
    }

    fun cancel() {
        zone = null
        from = -1
        to = -1
        offset = Offset.Zero
        moved = false
        keys = emptyList()
    }

    /** How far the tile at [index] should slide to make room. Zero for the dragged tile itself. */
    fun shift(zone: Zone, index: Int): Offset {
        if (this.zone != zone || from < 0 || index == from) return Offset.Zero
        val map = slots.getValue(zone)
        val here = map[index] ?: return Offset.Zero
        val there = map[Reorder.previewIndex(index, from, to)] ?: return Offset.Zero
        return there.topLeft - here.topLeft
    }
}
