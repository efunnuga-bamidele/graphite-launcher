package dev.graphite.launcher.ui

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.AlarmClock
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.graphite.launcher.AppEntry
import dev.graphite.launcher.HomeLayout
import dev.graphite.launcher.LauncherViewModel
import dev.graphite.launcher.WidgetController
import dev.graphite.launcher.WidgetEntry
import dev.graphite.launcher.WidgetLayout
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    dock: List<AppEntry>,
    pinned: List<AppEntry>,
    suggested: List<AppEntry>,
    badges: Set<String>,
    actions: AppActions,
    drag: DragReorder,
    widgets: List<WidgetEntry>,
    widgetHost: WidgetController,
    onSearch: () -> Unit,
    onStart: (Intent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = LocalSettings.current
    val columns = settings.columns
    val iconDp = HomeLayout.iconDp(settings.iconSize, columns)
    val rowDp = HomeLayout.rowDp(iconDp, settings.showLabels)
    val showSuggested = settings.showSuggestions && suggested.isNotEmpty()
    drag.slopPx = with(LocalDensity.current) { 10.dp.toPx() }

    Column(
        modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(20.dp))
        ClockBlock(onStart)
        Spacer(Modifier.height(12.dp))

        // Everything between the clock and the search bar: widgets on top, apps at the bottom.
        // Only as many pinned rows are drawn as the space left by the widgets can hold.
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                // A dragged icon must pass over the search bar and dock, not under them.
                .zIndex(if (drag.zone == Zone.PINNED) 1f else 0f),
        ) {
            val wantedRows = (pinned.size + columns - 1) / columns
            val totalDp = maxHeight.value.toInt()
            // Read here: inside the Column below, the constraints are out of scope.
            val widthDp = maxWidth.value.toInt()
            val widgetDp = WidgetLayout.reservedDp(widgets.map { it.rows }, totalDp)
            val rows = HomeLayout.pinnedRows(totalDp - widgetDp, rowDp, showSuggested, wantedRows)
            val shown = pinned.take(rows * columns)
            val shownKeys = remember(shown) { shown.map { it.key } }
            Column(Modifier.fillMaxSize()) {
                if (widgets.isEmpty()) {
                    Spacer(Modifier.weight(1f))
                } else {
                    WidgetArea(
                        widgets = widgets,
                        host = widgetHost,
                        widthDp = widthDp,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = WidgetLayout.GAP_DP.dp),
                    )
                }
                if (showSuggested) {
                    SectionLabel("Suggested", Modifier.padding(start = 6.dp, bottom = 4.dp))
                    AppRow(suggested, columns, iconDp.dp, settings.showLabels, badges, actions)
                    Spacer(Modifier.height(10.dp))
                }
                if (shown.isNotEmpty()) {
                    SectionLabel("Pinned", Modifier.padding(start = 6.dp, bottom = 4.dp))
                    shown.chunked(columns).forEachIndexed { rowIndex, row ->
                        val first = rowIndex * columns
                        val holdsDragged = drag.zone == Zone.PINNED && drag.from in first until first + columns
                        AppRow(
                            apps = row,
                            columns = columns,
                            iconSize = iconDp.dp,
                            showLabels = settings.showLabels,
                            badges = badges,
                            actions = actions,
                            // The row holding the dragged icon is drawn above the other rows.
                            modifier = Modifier.zIndex(if (holdsDragged) 1f else 0f),
                            slot = { i -> DragSlot(drag, Zone.PINNED, first + i, shownKeys) },
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        SearchPill(onSearch)
        Spacer(Modifier.height(12.dp))
        Dock(dock, HomeLayout.iconDp(settings.iconSize, LauncherViewModel.DOCK_MAX).dp, badges, actions, drag)
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun AppRow(
    apps: List<AppEntry>,
    columns: Int,
    iconSize: Dp,
    showLabels: Boolean,
    badges: Set<String>,
    actions: AppActions,
    modifier: Modifier = Modifier,
    slot: ((Int) -> DragSlot)? = null,
) {
    Row(modifier.fillMaxWidth()) {
        apps.forEachIndexed { i, app ->
            AppCell(app, iconSize, showLabels, app.packageName in badges, actions, Modifier.weight(1f), slot?.invoke(i))
        }
        repeat(columns - apps.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun SearchPill(onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(G.Glass)
            .border(1.dp, G.Outline, shape)
            .clickable(onClickLabel = "Search apps", onClick = onClick)
            .padding(horizontal = 16.dp),
    ) {
        Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Text(
            "Search apps",
            color = G.TextDim,
            fontSize = 15.sp,
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        )
        Icon(Icons.Outlined.KeyboardArrowUp, null, tint = G.TextFaint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun Dock(dock: List<AppEntry>, iconSize: Dp, badges: Set<String>, actions: AppActions, drag: DragReorder) {
    val shape = RoundedCornerShape(30.dp)
    val keys = remember(dock) { dock.map { it.key } }
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            // Shaped background rather than a clip, so an icon can be dragged past the edge.
            .background(G.Glass, shape)
            .border(1.dp, G.Outline, shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        if (dock.isEmpty()) {
            Text(
                "Long-press any app to add it to the dock",
                color = G.TextFaint,
                fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 22.dp),
            )
        }
        dock.forEachIndexed { i, app ->
            AppCell(
                app = app,
                iconSize = iconSize,
                showLabel = false,
                badge = app.packageName in badges,
                actions = actions,
                slot = DragSlot(drag, Zone.DOCK, i, keys),
            )
        }
    }
}

@Composable
private fun ClockBlock(onStart: (Intent) -> Unit) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var battery by remember { mutableIntStateOf(-1) }
    var charging by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                now = System.currentTimeMillis()
                if (intent.action == Intent.ACTION_BATTERY_CHANGED) {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    battery = if (level >= 0 && scale > 0) level * 100 / scale else -1
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { now = System.currentTimeMillis() }

    val date = Date(now)
    val is24 = DateFormat.is24HourFormat(context)
    val locale = Locale.getDefault()
    val time = SimpleDateFormat(if (is24) "HH:mm" else "h:mm", locale).format(date)
    val meridiem = if (is24) "" else SimpleDateFormat("a", locale).format(date)
    val day = SimpleDateFormat("EEEE, d MMMM", locale).format(date)
    val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Good night"
    }
    // Re-read on every tick so a newly set alarm shows up within a minute.
    val alarm = remember(now) {
        context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime?.let {
            SimpleDateFormat(if (is24) "EEE HH:mm" else "EEE h:mm a", locale).format(Date(it))
        }
    }
    val quiet = remember { MutableInteractionSource() }
    val tight = TextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))

    Column(Modifier.padding(start = 6.dp)) {
        Text(
            text = day,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
            modifier = Modifier.clickable(quiet, null, onClickLabel = "Open calendar") {
                onStart(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR))
            },
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.clickable(quiet, null, onClickLabel = "Open clock") {
                onStart(Intent(AlarmClock.ACTION_SHOW_ALARMS))
            },
        ) {
            Text(
                text = time,
                color = G.Text,
                fontSize = 56.sp,
                lineHeight = 60.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = (-1.5).sp,
                style = tight,
            )
            if (meridiem.isNotEmpty()) {
                Text(
                    text = meridiem,
                    color = G.TextDim,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 6.dp, bottom = 9.dp),
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 6.dp),
        ) {
            Text(greeting, color = G.TextDim, fontSize = 14.sp)
            if (battery >= 0) InfoPill(if (charging) "Charging $battery%" else "Battery $battery%", battery <= 15 && !charging)
            if (alarm != null) InfoPill("Alarm $alarm", false)
        }
    }
}

@Composable
private fun InfoPill(text: String, alert: Boolean) {
    val shape = RoundedCornerShape(50)
    Text(
        text = text,
        color = if (alert) G.Danger else G.TextDim,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .clip(shape)
            .background(G.Glass)
            .border(1.dp, if (alert) G.Danger.copy(alpha = 0.5f) else G.Outline, shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
