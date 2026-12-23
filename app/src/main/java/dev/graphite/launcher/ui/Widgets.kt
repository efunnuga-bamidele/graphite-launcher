package dev.graphite.launcher.ui

import android.appwidget.AppWidgetHostView
import android.view.Gravity
import android.widget.TextView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dev.graphite.launcher.WidgetController
import dev.graphite.launcher.WidgetEntry
import dev.graphite.launcher.WidgetLayout

/**
 * The stack of widgets on the home screen, top to bottom in the saved order.
 * It scrolls only when the widgets are taller than the space, so a short stack never
 * gets in the way of the swipe that opens the drawer.
 */
@Composable
fun WidgetArea(
    widgets: List<WidgetEntry>,
    host: WidgetController,
    widthDp: Int,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    Column(
        verticalArrangement = Arrangement.spacedBy(WidgetLayout.GAP_DP.dp),
        modifier = modifier.verticalScroll(scroll, enabled = scroll.maxValue > 0),
    ) {
        widgets.forEach { entry ->
            // Keyed by id so moving a widget up or down keeps its live view.
            key(entry.id) { WidgetTile(entry, host, widthDp) }
        }
    }
}

@Composable
private fun WidgetTile(entry: WidgetEntry, host: WidgetController, widthDp: Int) {
    val heightDp = WidgetLayout.heightDp(entry.rows)
    AndroidView(
        factory = { context ->
            host.createView(context, entry.id) ?: TextView(context).apply {
                // The widget's app was uninstalled or disabled.
                text = "This widget is no longer available. Remove it in Graphite settings."
                gravity = Gravity.CENTER
                setTextColor(0xFF98A2B3.toInt())
                textSize = 13f
            }
        },
        update = { view -> if (view is AppWidgetHostView) host.resize(view, widthDp, heightDp) },
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape(22.dp)),
    )
}
