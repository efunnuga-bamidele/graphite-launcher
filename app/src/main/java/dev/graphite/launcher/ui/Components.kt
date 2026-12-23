package dev.graphite.launcher.ui

import android.graphics.Rect
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.graphite.launcher.AppEntry
import dev.graphite.launcher.IconCache
import dev.graphite.launcher.IconShape
import kotlin.math.roundToInt

/** What every app tile needs from its screen. */
class AppActions(
    val launch: (AppEntry, Rect?) -> Unit,
    val menu: (AppEntry) -> Unit,
)

@Composable
fun AppIcon(app: AppEntry, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val shape = LocalSettings.current.shape
    // One render size for every place an icon appears, so each icon is shaped once.
    val px = with(LocalDensity.current) { 60.dp.roundToPx() }
    val key = IconCache.key(app, shape, px)
    var bitmap by remember(key) { mutableStateOf(IconCache.peek(key)) }
    LaunchedEffect(key) {
        if (bitmap == null) bitmap = IconCache.load(context, app, shape, px)
    }
    Box(modifier.size(size)) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current,
                contentDescription = null,
                filterQuality = FilterQuality.Medium,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .clip(if (shape == IconShape.CIRCLE) CircleShape else RoundedCornerShape(30))
                    .background(G.SurfaceHi),
            )
        }
    }
}

/**
 * One app tile. With a [slot] it can also be dragged to a new place: long-press and move to
 * reorder, long-press and let go for the menu.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppCell(
    app: AppEntry,
    iconSize: Dp,
    showLabel: Boolean,
    badge: Boolean,
    actions: AppActions,
    modifier: Modifier = Modifier,
    slot: DragSlot? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val clickPressed by interaction.collectIsPressedAsState()
    var touchPressed by remember { mutableStateOf(false) }
    val dragged = slot != null && slot.state.isDragged(slot.zone, slot.index)
    val scale by animateFloatAsState(
        targetValue = when {
            dragged -> 1.12f
            clickPressed || touchPressed -> 0.88f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    val haptics = LocalHapticFeedback.current
    // Plain holder, not state: the bounds are only read at tap time.
    val bounds = remember { arrayOfNulls<Rect>(1) }
    // The gesture blocks below outlive recompositions, so they read the latest values through these.
    val currentApp by rememberUpdatedState(app)
    val currentActions by rememberUpdatedState(actions)
    val currentSlot by rememberUpdatedState(slot)

    val gestures = if (slot == null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = null,
            onClickLabel = "Open ${app.label}",
            onLongClickLabel = "Options for ${app.label}",
            onLongClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                actions.menu(app)
            },
            onClick = { actions.launch(app, bounds[0]) },
        )
    } else {
        Modifier
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick("Open ${app.label}") {
                    currentActions.launch(currentApp, bounds[0])
                    true
                }
                onLongClick("Options for ${app.label}") {
                    currentActions.menu(currentApp)
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        touchPressed = true
                        tryAwaitRelease()
                        touchPressed = false
                    },
                    onTap = { currentActions.launch(currentApp, bounds[0]) },
                )
            }
            // Listed after the tap detector so it sees events first: once a long-press starts,
            // it consumes the rest of the gesture and no tap is reported on release.
            .pointerInput(Unit) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        currentSlot?.let { s ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            s.state.start(s.zone, s.index, s.keys)
                        }
                    },
                    onDragEnd = {
                        val state = currentSlot?.state
                        if (state != null && !state.finish()) currentActions.menu(currentApp)
                    },
                    onDragCancel = { currentSlot?.state?.cancel() },
                    onDrag = { change, amount ->
                        change.consume()
                        if (currentSlot?.state?.drag(amount) == true) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                )
            }
    }

    // Neighbours glide aside during a drag; the dragged tile itself tracks the finger exactly.
    val shiftTarget = if (slot != null && !dragged) slot.state.shift(slot.zone, slot.index) else Offset.Zero
    val shift by animateOffsetAsState(
        targetValue = shiftTarget,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "shift",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .zIndex(if (dragged) 1f else 0f)
            // Measured before the translation below, so a slot's position never includes its own slide.
            .onGloballyPositioned { if (slot != null) slot.state.place(slot.zone, slot.index, it.boundsInRoot()) }
            .graphicsLayer {
                if (slot != null) {
                    val state = slot.state
                    // Only an active drag moves tiles, so they snap home the moment it ends.
                    val t = when {
                        state.isDragged(slot.zone, slot.index) -> state.offset
                        state.active -> shift
                        else -> Offset.Zero
                    }
                    translationX = t.x
                    translationY = t.y
                }
            }
            .then(gestures)
            .padding(vertical = 8.dp),
    ) {
        Box(
            Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .onGloballyPositioned {
                    val r = it.boundsInWindow()
                    bounds[0] = Rect(r.left.roundToInt(), r.top.roundToInt(), r.right.roundToInt(), r.bottom.roundToInt())
                },
        ) {
            AppIcon(app, iconSize)
            if (badge) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-3).dp)
                        .size(12.dp)
                        .background(G.Bg0, CircleShape)
                        .padding(2.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
            }
        }
        if (showLabel) {
            Text(
                text = app.label,
                color = G.Text.copy(alpha = 0.86f),
                fontSize = 12.sp,
                lineHeight = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, top = 7.dp),
            )
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(50)
    Text(
        text = text,
        color = if (selected) accent else G.TextDim,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
        modifier = modifier
            .clip(shape)
            .background(if (selected) accent.copy(alpha = 0.14f) else G.Glass)
            .border(1.dp, if (selected) accent.copy(alpha = 0.55f) else G.Outline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    androidx.compose.foundation.layout.Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            Modifier
                .size(width = 3.dp, height = 12.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)),
        )
        Text(
            text = text.uppercase(),
            color = G.TextDim,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.4.sp,
            modifier = Modifier.padding(start = 8.dp),
        )
        if (trailing != null) {
            Text(
                text = trailing,
                color = G.TextFaint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
    }
}
