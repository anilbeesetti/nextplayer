package dev.anilbeesetti.nextplayer.navigation

import android.os.Build
import android.view.RoundedCorner
import androidx.annotation.StringRes
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import dev.anilbeesetti.nextplayer.core.model.BottomBarStyle
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.feature.more.navigation.MoreRoute
import dev.anilbeesetti.nextplayer.feature.network.navigation.NetworkRoute
import dev.anilbeesetti.nextplayer.feature.playlist.navigation.PlaylistListRoute
import dev.anilbeesetti.nextplayer.feature.videopicker.navigation.MediaPickerRoute
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

/**
 * Top-level destinations shown in the bottom bar / nav rail. The first entry is the start (exit)
 * destination — pressing back from any other tab returns here before leaving the app.
 */
enum class TopLevelDestination(
    val route: NavKey,
    val icon: ImageVector,
    @StringRes val labelRes: Int,
    val outlineIcon: ImageVector = icon,
) {
    MEDIA(
        MediaPickerRoute(),
        NextIcons.Video,
        R.string.videos,
        NextIcons.VideoOutline,
    ),
    PLAYLISTS(
        PlaylistListRoute,
        NextIcons.Playlist,
        R.string.playlists,
        NextIcons.PlaylistOutline,
    ),
    NETWORK(
        NetworkRoute,
        NextIcons.Network,
        R.string.network,
        NextIcons.NetworkOutline,
    ),
    MORE(
        MoreRoute,
        NextIcons.More,
        R.string.more,
    ),
}

@Composable
fun rememberTopLevelNavState(): TopLevelNavState {
    val destinations = TopLevelDestination.entries
    // Each tab keeps its own back stack; rememberNavBackStack persists it across config change and
    // process death.
    val backStacks = destinations.associate { dest ->
        val backStack = rememberNavBackStack(dest.route)
        backStack.ensureRoot(dest.route)
        dest.route to backStack
    }
    val selectedIndex = rememberSaveable { mutableIntStateOf(value = 0) }
    return remember(
        backStacks,
        selectedIndex,
    ) {
        TopLevelNavState(
            destinations = destinations,
            backStacks = backStacks,
            selectedIndexState = selectedIndex,
        )
    }
}

/**
 * Holds the per-tab back stacks and the currently selected tab, and flattens them into the single
 * list of entries that [androidx.navigation3.ui.NavDisplay] renders.
 *
 * The start tab's stack is always kept at the base, so a non-start tab is displayed *on top* of it;
 * this makes back navigation from a secondary tab fall through to the start tab.
 */
@Stable
class TopLevelNavState(
    val destinations: List<TopLevelDestination>,
    val backStacks: Map<NavKey, NavBackStack<NavKey>>,
    private val selectedIndexState: MutableIntState,
) {
    var selectedIndex by selectedIndexState
        private set

    private val startRoute: NavKey get() = destinations.first().route

    val topLevelRoute: NavKey get() = destinations[selectedIndex].route

    /** The back stack of the currently selected tab — navigation targets are added here. */
    val currentStack: NavBackStack<NavKey> get() = backStacks.getValue(key = topLevelRoute)

    val hasInAppBackDestination: Boolean get() = selectedIndex != 0 || currentStack.size > 1

    private val stacksInUse: List<NavKey>
        get() = if (selectedIndex == 0) {
            listOf(element = startRoute)
        } else {
            listOf(
                startRoute,
                topLevelRoute,
            )
        }

    /** Raw routes and Navigation 3 content keys mapped to their position in the tab bar. */
    internal val topLevelIndices: Map<Any, Int> = buildMap {
        destinations.forEachIndexed { index, destination ->
            put(
                destination.route,
                index,
            )
            put(
                NavEntry(key = destination.route) {}.contentKey,
                index,
            )
        }
    }
    val topLevelContentKeys: Set<Any> = topLevelIndices.keys

    fun switchTo(route: NavKey) {
        val index = destinations.indexOfFirst { it.route == route }
        if (index >= 0) selectedIndex = index
    }

    fun goBack() {
        val stack = currentStack
        when {
            stack.size > 1 -> stack.removeLastOrNull()
            selectedIndex != 0 -> selectedIndex = 0
        }
    }

    @Composable
    fun rememberEntries(
        entryProvider: (NavKey) -> NavEntry<NavKey>,
        entryDecorator: NavEntryDecorator<NavKey>,
    ): SnapshotStateList<NavEntry<NavKey>> {
        val decoratedByRoute = LinkedHashMap<NavKey, List<NavEntry<NavKey>>>()
        for (dest in destinations) {
            decoratedByRoute[dest.route] = rememberDecoratedNavEntries(
                backStack = backStacks.getValue(dest.route),
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                    entryDecorator,
                ),
                entryProvider = entryProvider,
            )
        }
        return stacksInUse.flatMap { decoratedByRoute.getValue(key = it) }.toMutableStateList()
    }
}

fun TopLevelNavState.isNavigationBetweenTopLevelDestinations(
    initialState: Scene<NavKey>,
    targetState: Scene<NavKey>,
): Boolean = topLevelContentKeys.run {
    contains(initialState.entries.lastOrNull()?.contentKey) &&
        contains(targetState.entries.lastOrNull()?.contentKey)
}

// Timings measured from the system activity transition (ColorOS 16 Settings), which apps can't
// borrow directly for in-activity navigation.
private const val PUSH_DURATION_MILLIS = 320
private const val POP_DURATION_MILLIS = 360
private const val TAB_SLIDE_DURATION_MILLIS = 300
private val PushEasing = CubicBezierEasing(
    0.3f,
    0.7f,
    0.5f,
    1f,
)
private val PopEasing = CubicBezierEasing(
    0.3f,
    0.3f,
    0.3f,
    1f,
)
private const val PARALLAX_FRACTION = 0.3f
private const val PREDICTIVE_PARALLAX_FRACTION = 0.25f
private const val MAX_SCRIM_ALPHA = 0.5f

// Quick Back can select the pop spec while the animated scenes still describe the push.
// Keep the direction tied to those scenes so the slide can reverse smoothly.
private fun Scene<NavKey>.isPoppingTo(targetState: Scene<NavKey>): Boolean = previousEntries.any {
    it.contentKey == targetState.entries.lastOrNull()?.contentKey
}

internal fun TopLevelNavState.navigationTransition(
    initialState: Scene<NavKey>,
    targetState: Scene<NavKey>,
    layoutDirection: LayoutDirection,
    isPredictive: Boolean = false,
): ContentTransform {
    val fromTab = topLevelIndices[initialState.entries.lastOrNull()?.contentKey]
    val toTab = topLevelIndices[targetState.entries.lastOrNull()?.contentKey]
    if (fromTab != null && toTab != null) {
        val towardEnd = toTab > fromTab
        val direction = if (towardEnd == (layoutDirection == LayoutDirection.Ltr)) 1 else -1
        val tabSlide = tween<IntOffset>(
            durationMillis = TAB_SLIDE_DURATION_MILLIS,
            easing = if (isPredictive) LinearEasing else EaseInOut,
        )
        return slideInHorizontally(
            initialOffsetX = { direction * it },
            animationSpec = tabSlide,
        ) togetherWith slideOutHorizontally(
            targetOffsetX = { -direction * it },
            animationSpec = tabSlide,
        )
    }

    val isPop = initialState.isPoppingTo(targetState)
    // Predictive back seeks this transition with the gesture progress, so keep it linear to track
    // the finger.
    val animationSpec = when {
        isPredictive -> tween<IntOffset>(
            durationMillis = POP_DURATION_MILLIS,
            easing = LinearEasing,
        )

        isPop -> tween(
            durationMillis = POP_DURATION_MILLIS,
            easing = PopEasing,
        )

        else -> tween(
            durationMillis = PUSH_DURATION_MILLIS,
            easing = PushEasing,
        )
    }
    val parallax = if (isPredictive) PREDICTIVE_PARALLAX_FRACTION else PARALLAX_FRACTION
    return slideInHorizontally(
        initialOffsetX = { if (isPop) -(it * parallax).toInt() else it },
        animationSpec = animationSpec,
    ) togetherWith slideOutHorizontally(
        targetOffsetX = { if (isPop) it else -(it * parallax).toInt() },
        animationSpec = animationSpec,
    )
}

/**
 * Matches the system activity transition: dims the screen underneath a push or pop and clips the
 * screen on top to the display's rounded corners, when the system reports them.
 */
@Composable
internal fun TopLevelNavState.navigationTransitionModifier(entry: NavEntry<NavKey>): Modifier {
    val visibility = LocalNavAnimatedContentScope.current.transition

    @Suppress("UNCHECKED_CAST")
    val scenes = visibility.parentTransition as? Transition<Scene<NavKey>> ?: return Modifier
    val initialState = scenes.currentState
    val targetState = scenes.targetState
    val isPop = initialState.isPoppingTo(targetState)
    val scrimAlpha = visibility.animateFloat(
        transitionSpec = {
            tween(
                durationMillis = if (isPop) POP_DURATION_MILLIS else PUSH_DURATION_MILLIS,
                easing = LinearEasing,
            )
        },
        label = "navigation_scrim",
    ) { if (it == EnterExitState.Visible) 0f else MAX_SCRIM_ALPHA }
    val cornerShape = rememberDisplayCornerShape()

    val isSliding = initialState != targetState &&
        !isNavigationBetweenTopLevelDestinations(
            initialState,
            targetState,
        )
    val bottomScene = if (isPop) targetState else initialState
    val drawScrim = isSliding && entry.contentKey == bottomScene.entries.lastOrNull()?.contentKey
    // Keep the drawing modifier in place when the slide settles to avoid swapping graphics layers.
    return Modifier.drawWithCache {
        val cornerPath = if (isSliding && !drawScrim && cornerShape != null) {
            val outline = cornerShape.createOutline(
                size = size,
                layoutDirection = layoutDirection,
                density = this,
            )
            Path().apply { addOutline(outline) }
        } else {
            null
        }
        onDrawWithContent {
            if (cornerPath != null) {
                clipPath(cornerPath) { this@onDrawWithContent.drawContent() }
            } else {
                drawContent()
            }
            if (drawScrim) {
                drawRect(
                    color = Color.Black,
                    alpha = scrimAlpha.value,
                )
            }
        }
    }
}

@Composable
private fun rememberDisplayCornerShape(): Shape? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val insets = LocalView.current.rootWindowInsets ?: return null
    return remember(insets) {
        fun radius(position: Int) = insets.getRoundedCorner(position)?.radius?.toFloat() ?: 0f
        val topLeft = radius(RoundedCorner.POSITION_TOP_LEFT)
        val topRight = radius(RoundedCorner.POSITION_TOP_RIGHT)
        val bottomRight = radius(RoundedCorner.POSITION_BOTTOM_RIGHT)
        val bottomLeft = radius(RoundedCorner.POSITION_BOTTOM_LEFT)
        if (topLeft + topRight + bottomRight + bottomLeft == 0f) {
            null
        } else {
            AbsoluteRoundedCornerShape(
                topLeft = topLeft,
                topRight = topRight,
                bottomRight = bottomRight,
                bottomLeft = bottomLeft,
            )
        }
    }
}

@Composable
fun NextNavigationBar(state: TopLevelNavState, style: BottomBarStyle, hazeState: HazeState?) {
    if (style == BottomBarStyle.MATERIAL) {
        val containerColor = NavigationBarDefaults.containerColor
        NavigationBar(
            modifier = hazeState?.let {
                Modifier.bottomBarBlur(
                    state = it,
                    color = containerColor,
                )
            } ?: Modifier,
            containerColor = if (hazeState == null) containerColor else Color.Transparent,
            windowInsets = NavigationBarDefaults.windowInsets.union(
                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal),
            ),
        ) {
            state.destinations.forEach { destination ->
                val selected = destination.route == state.topLevelRoute
                NavigationBarItem(
                    selected = selected,
                    onClick = { state.switchTo(destination.route) },
                    icon = {
                        BottomNavigationIcon(
                            destination = destination,
                            selected = selected,
                        )
                    },
                    label = { Text(text = stringResource(destination.labelRes)) },
                    modifier = Modifier.tvFocusRing(shape = MaterialTheme.shapes.large),
                )
            }
        }
        return
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .floatingBarBackdrop(
                state = hazeState,
                color = MaterialTheme.colorScheme.background,
            )
            .navigationBarsPadding()
            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
            .padding(bottom = 12.dp)
            .padding(horizontal = 16.dp)
            .pointerInput(key1 = Unit) {},
        contentAlignment = Alignment.BottomCenter,
    ) {
        NavigationView(
            modifier = Modifier.widthIn(max = 352.dp).fillMaxWidth(),
            destinations = state.destinations,
            isSelected = { it.route == state.topLevelRoute },
            onDestinationClick = { state.switchTo(it.route) },
            hazeState = hazeState,
        )
    }
}

@Composable
fun NavigationView(
    modifier: Modifier = Modifier,
    destinations: List<TopLevelDestination>,
    isSelected: (TopLevelDestination) -> Boolean,
    onDestinationClick: (TopLevelDestination) -> Unit,
    hazeState: HazeState? = null,
) {
    val containerColor = MaterialTheme.colorScheme.surfaceContainer
    val borderAlpha = if (containerColor.luminance() >= 0.5f) 0.06f else 0.10f
    val borderColor = MaterialTheme.colorScheme.scrim.copy(alpha = borderAlpha)
        .compositeOver(containerColor)
    val selectedIndex = destinations.indexOfFirst(isSelected)
    var dragPosition by remember(destinations) { mutableStateOf<Float?>(null) }
    val pillPosition by animateFloatAsState(
        targetValue = dragPosition ?: selectedIndex.toFloat(),
        animationSpec = if (dragPosition == null) {
            MaterialTheme.motionScheme.defaultSpatialSpec()
        } else {
            snap()
        },
        label = "Tab selection pill",
    )
    val activeIndex = dragPosition?.roundToInt() ?: selectedIndex
    val currentOnDestinationClick by rememberUpdatedState(onDestinationClick)
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val lastIndex = destinations.lastIndex
    val tabGap = 2.dp
    val pillColor = MaterialTheme.colorScheme.secondaryContainer

    Row(
        modifier = modifier
            .dropShadow(
                shape = CircleShape,
                shadow = Shadow(
                    radius = 12.dp,
                    spread = 2.dp,
                    color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.10f),
                    offset = DpOffset(
                        x = 0.dp,
                        y = 2.dp,
                    ),
                ),
            )
            .clip(shape = CircleShape)
            .then(
                if (hazeState == null) {
                    Modifier.background(containerColor)
                } else {
                    Modifier.bottomBarBlur(
                        state = hazeState,
                        color = containerColor,
                    )
                },
            )
            .border(
                width = 1.dp,
                color = borderColor,
                shape = CircleShape,
            )
            .padding(4.dp)
            .selectableGroup()
            .pointerInput(
                destinations,
                selectedIndex,
                isRtl,
            ) {
                if (selectedIndex < 0) return@pointerInput
                val gapPx = tabGap.toPx()
                detectHorizontalDragGestures(
                    onDragStart = { dragPosition = pillPosition },
                    onDragCancel = { dragPosition = null },
                    onDragEnd = {
                        val target = dragPosition?.roundToInt()
                        dragPosition = null
                        if (target != null && target != selectedIndex) {
                            currentOnDestinationClick(destinations[target])
                        }
                    },
                    onHorizontalDrag = { _, delta ->
                        val tabStep = (size.width + gapPx) / destinations.size
                        val logicalDelta = if (isRtl) -delta else delta
                        val position = dragPosition ?: selectedIndex.toFloat()
                        dragPosition = (position + logicalDelta / tabStep)
                            .coerceIn(
                                0f,
                                lastIndex.toFloat(),
                            )
                    },
                )
            }
            .drawBehind {
                if (selectedIndex >= 0) {
                    val gapPx = tabGap.toPx()
                    val tabWidth = (size.width - gapPx * lastIndex) / destinations.size
                    val position = pillPosition.coerceIn(
                        0f,
                        lastIndex.toFloat(),
                    )
                    val physicalPosition = if (isRtl) lastIndex - position else position
                    drawRoundRect(
                        color = pillColor,
                        topLeft = Offset(
                            physicalPosition * (tabWidth + gapPx),
                            0f,
                        ),
                        size = Size(
                            tabWidth,
                            size.height,
                        ),
                        cornerRadius = CornerRadius(size.height / 2),
                    )
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(tabGap),
    ) {
        destinations.forEachIndexed { index, destination ->
            val isActive = index == activeIndex
            Column(
                modifier = Modifier
                    .weight(1f)
                    .tvFocusRing(shape = RoundedCornerShape(99.dp))
                    .clip(shape = CircleShape)
                    .selectable(
                        selected = index == selectedIndex,
                        onClick = { onDestinationClick(destination) },
                        role = Role.Tab,
                        indication = null,
                        interactionSource = null,
                    )
                    .padding(
                        horizontal = 4.dp,
                        vertical = 8.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                CompositionLocalProvider(
                    value = LocalContentColor provides if (isActive) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ) {
                    BottomNavigationIcon(
                        destination = destination,
                        selected = isActive,
                    )
                    Text(
                        text = stringResource(destination.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavigationIcon(destination: TopLevelDestination, selected: Boolean) {
    Crossfade(
        targetState = if (selected) destination.icon else destination.outlineIcon,
        modifier = Modifier.size(24.dp),
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "Bottom navigation icon",
    ) { icon ->
        Icon(
            imageVector = icon,
            contentDescription = null,
        )
    }
}

@Composable
fun NextNavigationRail(state: TopLevelNavState, modifier: Modifier = Modifier) {
    NavigationRail(
        modifier = modifier.fillMaxHeight(),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(
                8.dp,
                Alignment.CenterVertically,
            ),
        ) {
            state.destinations.forEach { dest ->
                val selected = state.topLevelRoute == dest.route
                Box(
                    Modifier
                        .tvFocusRing(shape = RoundedCornerShape(99.dp))
                        .clip(shape = CircleShape)
                        .selectable(
                            selected = state.topLevelRoute == dest.route,
                            onClick = { state.switchTo(dest.route) },
                            role = Role.Tab,
                        )
                        .background(
                            color = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                Color.Transparent
                            },
                        )
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                    propagateMinConstraints = true,
                ) {
                    CompositionLocalProvider(
                        value = LocalContentColor provides if (selected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}
