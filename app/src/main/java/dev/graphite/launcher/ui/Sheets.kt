package dev.graphite.launcher.ui

import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.provider.Settings as SystemSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.graphite.launcher.Accent
import dev.graphite.launcher.AppEntry
import dev.graphite.launcher.Badges
import dev.graphite.launcher.Category
import dev.graphite.launcher.HomeLayout
import dev.graphite.launcher.IconShape
import dev.graphite.launcher.IconSize
import dev.graphite.launcher.LauncherViewModel
import dev.graphite.launcher.WidgetController
import dev.graphite.launcher.WidgetLayout

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Sheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = G.Surface,
        contentColor = G.Text,
        scrimColor = Color.Black.copy(alpha = 0.6f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 12.dp),
        ) { content() }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    tint: Color = G.Text,
    subtitle: String? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
    ) {
        Icon(icon, null, tint = if (tint == G.Text) G.TextDim else tint, modifier = Modifier.size(22.dp))
        Column(Modifier.padding(start = 18.dp)) {
            Text(title, color = tint, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = G.TextDim, fontSize = 12.sp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppMenuSheet(
    app: AppEntry,
    vm: LauncherViewModel,
    inDock: Boolean,
    isPinned: Boolean,
    dockSize: Int,
    pinnedFull: Boolean,
    onDismiss: () -> Unit,
) {
    val shortcuts: List<ShortcutInfo> = remember(app.key) { vm.repo.shortcuts(app) }
    var pickingCategory by remember { mutableStateOf(false) }
    fun act(block: () -> Unit) {
        block()
        onDismiss()
    }

    Sheet(onDismiss) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 14.dp),
        ) {
            AppIcon(app, 52.dp)
            Column(Modifier.padding(start = 16.dp)) {
                Text(app.label, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(app.category.title, color = MaterialTheme.colorScheme.primary, fontSize = 13.sp)
            }
        }
        HorizontalDivider(color = G.Outline)

        shortcuts.forEach { shortcut ->
            ActionRow(
                icon = Icons.Outlined.PlayArrow,
                title = (shortcut.shortLabel ?: shortcut.longLabel ?: "Shortcut").toString(),
                onClick = { act { vm.repo.startShortcut(shortcut) } },
            )
        }
        if (shortcuts.isNotEmpty()) HorizontalDivider(color = G.Outline)

        ActionRow(
            icon = Icons.Outlined.Star,
            title = if (inDock) "Remove from dock" else "Add to dock",
            onClick = { act { vm.toggleDock(app, dockSize) } },
        )
        if (isPinned || !pinnedFull) {
            ActionRow(
                icon = Icons.Outlined.Home,
                title = if (isPinned) "Unpin from home" else "Pin to home",
                onClick = { act { vm.togglePinned(app) } },
            )
        }
        if (inDock || isPinned) {
            ActionRow(Icons.Outlined.KeyboardArrowUp, "Move earlier", onClick = { vm.move(app, -1) })
            ActionRow(Icons.Outlined.KeyboardArrowDown, "Move later", onClick = { vm.move(app, 1) })
        }
        ActionRow(
            icon = Icons.Outlined.Edit,
            title = "Change category",
            subtitle = if (pickingCategory) null else app.category.title,
            onClick = { pickingCategory = !pickingCategory },
        )
        if (pickingCategory) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 10.dp),
            ) {
                Category.entries.forEach { category ->
                    Chip(category.title, category == app.category, {
                        act { vm.store.setCategory(app.key, category) }
                    })
                }
            }
        }
        ActionRow(
            icon = Icons.Outlined.Lock,
            title = "Hide from launcher",
            subtitle = "Bring it back from Settings › Hidden apps",
            onClick = {
                act {
                    vm.store.setHidden(app.key, true)
                    vm.store.setDock(vm.store.dock.value - app.key)
                    vm.store.setPinned(vm.store.pinned.value - app.key)
                }
            },
        )
        ActionRow(Icons.Outlined.Info, "App info", onClick = { act { vm.appInfo(app) } })
        if (!app.isSystem) {
            ActionRow(Icons.Outlined.Delete, "Uninstall", onClick = { act { vm.uninstall(app) } }, tint = G.Danger)
        }
    }
}

@Composable
private fun SettingsHeader(text: String) {
    SectionLabel(text, Modifier.padding(start = 24.dp, top = 22.dp, bottom = 6.dp))
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 24.dp, vertical = 10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp)
            if (subtitle != null) Text(subtitle, color = G.TextDim, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun <T> ChoiceRow(title: String, options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit) {
    Column(Modifier.padding(horizontal = 24.dp, vertical = 10.dp)) {
        Text(title, fontSize = 15.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
            options.forEach { option -> Chip(label(option), option == selected, { onPick(option) }) }
        }
    }
}

/** Lists every widget the installed apps offer. Picking one starts the add-widget flow. */
@Composable
fun WidgetPickerSheet(host: WidgetController, onPick: (AppWidgetProviderInfo) -> Unit, onDismiss: () -> Unit) {
    val choices = remember(host) { host.choices() }
    Sheet(onDismiss) {
        Text(
            "Add a widget",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        if (choices.isEmpty()) {
            Text(
                "No app on this phone offers a widget.",
                color = G.TextDim,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
            )
        }
        choices.groupBy { it.appLabel }.forEach { (appLabel, group) ->
            SettingsHeader(appLabel)
            group.forEach { choice ->
                val rows = WidgetLayout.defaultRows(choice.minHeightDp)
                ActionRow(
                    icon = Icons.Outlined.Add,
                    title = choice.label,
                    subtitle = if (rows == 1) "1 row tall" else "$rows rows tall",
                    onClick = { onPick(choice.info) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(vm: LauncherViewModel, onAddWidget: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val settings = LocalSettings.current
    val allApps by vm.allApps.collectAsState()
    val hidden by vm.store.hidden.collectAsState()
    val hiddenApps = remember(allApps, hidden) { allApps.filter { it.key in hidden } }
    val widgets by vm.store.widgets.collectAsState()
    var dotsEnabled by remember { mutableStateOf(Badges.isEnabled(context)) }
    // The user returns here after granting access in system settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { dotsEnabled = Badges.isEnabled(context) }

    Sheet(onDismiss) {
        Text(
            "Graphite settings",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 24.dp),
        )

        SettingsHeader("Look")
        Column(Modifier.padding(horizontal = 24.dp, vertical = 10.dp)) {
            Text("Accent colour", fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 12.dp)) {
                Accent.entries.forEach { accent ->
                    val picked = accent == settings.accent
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .border(2.dp, if (picked) G.Text else Color.Transparent, CircleShape)
                            .padding(5.dp)
                            .background(accent.color, CircleShape)
                            .clickable(onClickLabel = accent.title) {
                                vm.store.updateSettings { it.copy(accent = accent) }
                            },
                    ) {
                        if (picked) Icon(Icons.Outlined.Check, null, tint = Color(0xFF05070A), modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
        ChoiceRow("Icon shape", IconShape.entries, settings.shape, { it.title }) { shape ->
            vm.store.updateSettings { it.copy(shape = shape) }
        }
        ChoiceRow("Icon size", IconSize.entries, settings.iconSize, { it.title }) { size ->
            vm.store.updateSettings { it.copy(iconSize = size) }
        }
        ChoiceRow("Apps per row", (HomeLayout.MIN_COLUMNS..HomeLayout.MAX_COLUMNS).toList(), settings.columns, { it.toString() }) { n ->
            vm.store.updateSettings { it.copy(columns = n) }
        }
        SwitchRow("App names on home", "Names always show in the app drawer", settings.showLabels) { on ->
            vm.store.updateSettings { it.copy(showLabels = on) }
        }
        SwitchRow("Show phone wallpaper", "Dimmed behind the home screen. Off gives a plain dark background.", settings.useWallpaper) { on ->
            vm.store.updateSettings { it.copy(useWallpaper = on) }
        }

        SettingsHeader("Widgets")
        ActionRow(
            icon = Icons.Outlined.Add,
            title = "Add a widget",
            subtitle = "Widgets sit between the clock and your apps",
            onClick = onAddWidget,
        )
        widgets.forEachIndexed { index, widget ->
            val label = remember(widget.id) { vm.widgetHost.label(widget.id) } ?: "Unavailable widget"
            Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                Text(label, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (widget.rows == 1) "1 row tall" else "${widget.rows} rows tall",
                    color = G.TextDim,
                    fontSize = 12.sp,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    if (index > 0) Chip("Move up", false, { vm.moveWidget(widget.id, -1) })
                    if (index < widgets.lastIndex) Chip("Move down", false, { vm.moveWidget(widget.id, 1) })
                    if (widget.rows > WidgetLayout.MIN_ROWS) Chip("Shorter", false, { vm.resizeWidget(widget.id, -1) })
                    if (widget.rows < WidgetLayout.MAX_ROWS) Chip("Taller", false, { vm.resizeWidget(widget.id, 1) })
                    Chip("Remove", false, { vm.removeWidget(widget.id) })
                }
            }
        }

        SettingsHeader("Behaviour")
        SwitchRow("Suggested apps", "Apps you usually open around this time of day", settings.showSuggestions) { on ->
            vm.store.updateSettings { it.copy(showSuggestions = on) }
        }
        SwitchRow("Group drawer by category", "Off shows one A–Z list", settings.groupDrawer) { on ->
            vm.store.updateSettings { it.copy(groupDrawer = on) }
        }
        ActionRow(
            icon = Icons.Outlined.Info,
            title = "Notification dots",
            subtitle = if (dotsEnabled) "On. Tap to manage access." else "Off. Tap to allow notification access.",
            onClick = { vm.start(Intent(SystemSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
        )
        ActionRow(
            icon = Icons.Outlined.Home,
            title = "Set as default launcher",
            subtitle = "Opens the system Home app setting",
            onClick = { vm.start(Intent(SystemSettings.ACTION_HOME_SETTINGS)) },
        )

        if (hiddenApps.isNotEmpty()) {
            SettingsHeader("Hidden apps")
            hiddenApps.forEach { app ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                ) {
                    AppIcon(app, 36.dp)
                    Text(
                        app.label,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 14.dp),
                    )
                    Chip("Show", false, { vm.store.setHidden(app.key, false) })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
