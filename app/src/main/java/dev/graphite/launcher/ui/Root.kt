package dev.graphite.launcher.ui

import android.annotation.SuppressLint
import android.app.SearchManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.graphite.launcher.AppEntry
import dev.graphite.launcher.Badges
import dev.graphite.launcher.Category
import dev.graphite.launcher.HomeLayout
import dev.graphite.launcher.LauncherViewModel
import dev.graphite.launcher.Suggest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.abs

/** Position of the app drawer: 0 is closed (home visible), 1 is fully open. */
class DrawerController(private val scope: CoroutineScope) {
    var progress by mutableFloatStateOf(0f)
        private set
    var heightPx = 1f
    private var job: Job? = null

    // Our own measure of the gesture, for when the platform reports no fling velocity.
    private var gestureStart = 0L
    private var gestureLast = 0L
    private var gestureDy = 0f

    fun dragBy(dy: Float) {
        job?.cancel()
        val now = SystemClock.uptimeMillis()
        if (now - gestureLast > GESTURE_GAP_MS) {
            gestureStart = now
            gestureDy = 0f
        }
        gestureLast = now
        gestureDy += dy
        progress = (progress - dy / heightPx).coerceIn(0f, 1f)
    }

    /** Finishes a drag: a clear flick decides, otherwise whichever side of [openAbove] it was left on. */
    fun settle(velocityY: Float, openAbove: Float) {
        // A very quick flick can end before the velocity tracker has enough samples and
        // report zero; fall back to distance over time for the whole gesture.
        val elapsed = (SystemClock.uptimeMillis() - gestureStart).coerceAtLeast(1L)
        val velocity = if (abs(velocityY) > 1f) velocityY else gestureDy * 1000f / elapsed
        val open = when {
            velocity < -FLICK -> true
            velocity > FLICK -> false
            else -> progress > openAbove
        }
        animateTo(open, velocity)
    }

    fun animateTo(open: Boolean, velocityY: Float = 0f) {
        job?.cancel()
        job = scope.launch {
            animate(
                initialValue = progress,
                targetValue = if (open) 1f else 0f,
                initialVelocity = -velocityY / heightPx,
                animationSpec = spring(dampingRatio = 1f, stiffness = 420f),
            ) { value, _ -> progress = value.coerceIn(0f, 1f) }
        }
    }

    fun snapClosed() {
        job?.cancel()
        progress = 0f
    }

    private companion object {
        const val FLICK = 700f
        const val GESTURE_GAP_MS = 150L
    }
}

/** Lets a downward drag at the top of the app list pull the drawer closed. */
private fun drawerScroll(drawer: DrawerController) = object : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && available.y < 0f && drawer.progress < 1f) {
            drawer.dragBy(available.y)
            return Offset(0f, available.y)
        }
        return Offset.Zero
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && available.y > 0f) {
            drawer.dragBy(available.y)
            return Offset(0f, available.y)
        }
        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (drawer.progress < 1f) {
            drawer.settle(available.y, openAbove = 0.8f)
            return available
        }
        return Velocity.Zero
    }
}

@SuppressLint("WrongConstant", "PrivateApi")
private fun expandNotifications(context: Context) {
    // There is no public API for a launcher to pull the shade down; this is the
    // long-standing route every third-party launcher uses.
    try {
        val service = context.getSystemService("statusbar")
        Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(service)
    } catch (e: ReflectiveOperationException) {
        // Not available on this build: the gesture simply does nothing.
    }
}

@Composable
fun LauncherRoot(vm: LauncherViewModel, onAddWidget: (AppWidgetProviderInfo) -> Unit) {
    val settings by vm.store.settings.collectAsState()
    CompositionLocalProvider(LocalSettings provides settings) {
        GraphiteTheme(settings.accent) { Launcher(vm, onAddWidget) }
    }
}

@Composable
private fun Launcher(vm: LauncherViewModel, onAddWidget: (AppWidgetProviderInfo) -> Unit) {
    val settings = LocalSettings.current
    val apps by vm.apps.collectAsState()
    val dockKeys by vm.store.dock.collectAsState()
    val pinnedKeys by vm.store.pinned.collectAsState()
    val stats by vm.store.stats.collectAsState()
    val widgets by vm.store.widgets.collectAsState()
    val badges by Badges.packages.collectAsState()
    val homeSignal by vm.homeSignal.collectAsState()

    val context = LocalContext.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()
    val drawer = remember { DrawerController(scope) }
    val focusRequester = remember { FocusRequester() }
    val drag = remember(vm) { DragReorder { zone, key, anchor -> vm.reorder(zone == Zone.DOCK, key, anchor) } }

    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<Category?>(null) }
    var menuKey by remember { mutableStateOf<String?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var wantKeyboard by remember { mutableStateOf(false) }
    var resumes by remember { mutableIntStateOf(0) }

    val byKey = remember(apps) { apps.associateBy { it.key } }
    val dock = remember(byKey, dockKeys) { dockKeys.mapNotNull(byKey::get).take(LauncherViewModel.DOCK_MAX) }
    val pinnedMax = settings.columns * HomeLayout.PINNED_ROWS
    val pinned = remember(byKey, pinnedKeys, pinnedMax) { pinnedKeys.mapNotNull(byKey::get).take(pinnedMax) }
    // Recomputed on every return to the launcher, so the row follows the time of day.
    val suggested: List<AppEntry> = remember(byKey, stats, dockKeys, pinnedKeys, settings.columns, resumes) {
        val taken = dockKeys.toSet() + pinnedKeys
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        Suggest.rank(stats, byKey.keys.filter { it !in taken }, hour, System.currentTimeMillis(), settings.columns)
            .mapNotNull(byKey::get)
    }

    val actions = remember(vm, view) {
        AppActions(launch = { app, bounds -> vm.launch(app, view, bounds) }, menu = { menuKey = it.key })
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { resumes++ }
    // Leaving for another app always returns to a clean home page.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        drawer.snapClosed()
        drag.cancel()
    }
    LaunchedEffect(homeSignal) {
        if (homeSignal > 0) {
            drag.cancel()
            menuKey = null
            showSettings = false
            showWidgetPicker = false
            drawer.animateTo(false)
        }
    }

    val closed by remember { derivedStateOf { drawer.progress == 0f } }
    val nearlyOpen by remember { derivedStateOf { drawer.progress > 0.9f } }
    LaunchedEffect(closed) {
        if (closed) {
            query = ""
            selected = null
            wantKeyboard = false
            focusManager.clearFocus()
            keyboard?.hide()
        }
    }
    LaunchedEffect(wantKeyboard, nearlyOpen) {
        if (wantKeyboard && nearlyOpen) {
            focusRequester.requestFocus()
            keyboard?.show()
            wantKeyboard = false
        }
    }

    BackHandler {
        when {
            query.isNotEmpty() -> query = ""
            selected != null -> selected = null
            !closed -> drawer.animateTo(false)
        }
    }

    val accent = MaterialTheme.colorScheme.primary
    val pullThreshold = with(LocalDensity.current) { 56.dp.toPx() }
    val pull = remember { floatArrayOf(0f) }
    val nested = remember(drawer) { drawerScroll(drawer) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        drawer.heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val width = constraints.maxWidth.toFloat()

        // Backdrop: the dimmed wallpaper, or a quiet graphite gradient with a faint accent glow.
        if (settings.useWallpaper) {
            // Lighter at the top so the wallpaper reads, darker behind the apps and dock.
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.30f), Color.Black.copy(alpha = 0.58f))),
                ),
            )
        } else {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(G.Bg1, G.Bg0))))
            Box(
                Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(width * 0.1f, 0f),
                        radius = width * 1.1f,
                    ),
                ),
            )
        }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = drawer.progress
                    alpha = (1f - p * 1.6f).coerceIn(0f, 1f)
                    val s = 1f - 0.05f * p
                    scaleX = s
                    scaleY = s
                }
                .draggable(
                    state = rememberDraggableState { dy ->
                        if (dy < 0f || drawer.progress > 0f) drawer.dragBy(dy) else pull[0] += dy
                    },
                    orientation = Orientation.Vertical,
                    onDragStarted = { pull[0] = 0f },
                    onDragStopped = { velocity ->
                        if (drawer.progress > 0f) {
                            drawer.settle(velocity, openAbove = 0.2f)
                        } else if (pull[0] > pullThreshold) {
                            expandNotifications(context)
                        }
                    },
                )
                .pointerInput(Unit) {
                    detectTapGestures(
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            showSettings = true
                        },
                    )
                },
        ) {
            HomeScreen(
                dock = dock,
                pinned = pinned,
                suggested = suggested,
                badges = badges,
                actions = actions,
                drag = drag,
                widgets = widgets,
                widgetHost = vm.widgetHost,
                onSearch = {
                    wantKeyboard = true
                    drawer.animateTo(true)
                },
                onStart = vm::start,
            )
        }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = (1f - drawer.progress) * drawer.heightPx }
                .background(G.Bg0.copy(alpha = 0.98f))
                // Swallow taps so nothing reaches the home page underneath.
                .pointerInput(Unit) { detectTapGestures { } }
                .draggable(
                    state = rememberDraggableState { dy -> drawer.dragBy(dy) },
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity -> drawer.settle(velocity, openAbove = 0.8f) },
                )
                .nestedScroll(nested),
        ) {
            Drawer(
                apps = apps,
                badges = badges,
                query = query,
                onQuery = { query = it },
                selected = selected,
                onSelect = { selected = it },
                focusRequester = focusRequester,
                actions = actions,
                onWebSearch = { text ->
                    if (text.isNotBlank()) vm.start(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, text))
                },
                onSettings = { showSettings = true },
                onToggleGrouping = { vm.store.updateSettings { it.copy(groupDrawer = !it.groupDrawer) } },
            )
        }
    }

    val menuApp = menuKey?.let(byKey::get)
    if (menuApp != null) {
        AppMenuSheet(
            app = menuApp,
            vm = vm,
            inDock = menuApp.key in dockKeys,
            isPinned = menuApp.key in pinnedKeys,
            dockSize = dock.size,
            pinnedFull = pinned.size >= pinnedMax,
            onDismiss = { menuKey = null },
        )
    }
    if (showSettings) {
        SettingsSheet(
            vm = vm,
            onAddWidget = {
                showSettings = false
                showWidgetPicker = true
            },
            onDismiss = { showSettings = false },
        )
    }
    if (showWidgetPicker) {
        WidgetPickerSheet(
            host = vm.widgetHost,
            onPick = { info ->
                showWidgetPicker = false
                onAddWidget(info)
            },
            onDismiss = { showWidgetPicker = false },
        )
    }
}
