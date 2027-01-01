package dev.anilbeesetti.nextplayer

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.LayerOutsets
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.common.service.system.SystemService
import dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService
import dev.anilbeesetti.nextplayer.core.model.BottomBarStyle
import dev.anilbeesetti.nextplayer.core.model.MiniPlayerProgressStyle
import dev.anilbeesetti.nextplayer.core.model.PlayerPreferences
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle
import dev.anilbeesetti.nextplayer.core.model.ThemeConfig
import dev.anilbeesetti.nextplayer.core.model.TypographyStyle
import dev.anilbeesetti.nextplayer.core.model.VideoTitleEllipsis
import dev.anilbeesetti.nextplayer.core.model.VideoTitleLineLimit
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.components.LocalPlaybackOverlayHiddenSetter
import dev.anilbeesetti.nextplayer.core.ui.components.LocalVideoTitleEllipsis
import dev.anilbeesetti.nextplayer.core.ui.components.LocalVideoTitleLineLimit
import dev.anilbeesetti.nextplayer.core.ui.components.thenIf
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.PlaybackOverlay
import dev.anilbeesetti.nextplayer.feature.player.PlayerActivity
import dev.anilbeesetti.nextplayer.feature.player.service.ACTION_EXPAND_PLAYBACK
import dev.anilbeesetti.nextplayer.navigation.ColorOsPredictiveBack
import dev.anilbeesetti.nextplayer.navigation.CustomizeControlsRoute
import dev.anilbeesetti.nextplayer.navigation.NextNavigationBar
import dev.anilbeesetti.nextplayer.navigation.NextNavigationRail
import dev.anilbeesetti.nextplayer.navigation.TopLevelDestination
import dev.anilbeesetti.nextplayer.navigation.TopLevelNavState
import dev.anilbeesetti.nextplayer.navigation.mediaNavGraph
import dev.anilbeesetti.nextplayer.navigation.moreNavGraph
import dev.anilbeesetti.nextplayer.navigation.navigationTransition
import dev.anilbeesetti.nextplayer.navigation.navigationTransitionModifier
import dev.anilbeesetti.nextplayer.navigation.networkNavGraph
import dev.anilbeesetti.nextplayer.navigation.openPlaylist
import dev.anilbeesetti.nextplayer.navigation.playlistNavGraph
import dev.anilbeesetti.nextplayer.navigation.rememberBottomBarHazeState
import dev.anilbeesetti.nextplayer.navigation.rememberTopLevelNavState
import dev.anilbeesetti.nextplayer.navigation.settingsNavGraph
import dev.chrisbanes.haze.hazeSource
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : AppCompatActivity() {

    private val mediaOperationsService: MediaOperationsService by inject()

    private val systemService: SystemService by inject()

    private val viewModel: MainViewModel by viewModel()

    private var pendingPlaylistId by mutableStateOf<Long?>(value = null)
    private var darkSystemBars = false
    private var playbackExpansionRequest by mutableStateOf(0L)
    private val colorOsPredictiveBack = ColorOsPredictiveBack(this)
    private var skipLayoutStudioResume = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        skipLayoutStudioResume = intent.action == ACTION_EXPAND_PLAYBACK
        if (skipLayoutStudioResume) PlayerActivity.prepareForExpandedControls()
        if (intent.action != ACTION_EXPAND_PLAYBACK) setIntent(intent)
        pendingPlaylistId = PlaylistShortcut.playlistId(intent = intent)
        if (intent.action ==
            ACTION_EXPAND_PLAYBACK
        ) {
            playbackExpansionRequest =
                android.os.SystemClock.elapsedRealtimeNanos()
        }
    }

    override fun onPostResume() {
        super.onPostResume()
        if (!skipLayoutStudioResume && intent.action == Intent.ACTION_MAIN) {
            PlayerActivity.resumeLayoutStudio()
        }
        skipLayoutStudioResume = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        if (intent.action == ACTION_EXPAND_PLAYBACK) PlayerActivity.prepareForExpandedControls()
        if (savedInstanceState == null) {
            pendingPlaylistId = PlaylistShortcut.playlistId(intent = intent)
        }
        playbackExpansionRequest = savedInstanceState?.getLong("playbackExpansionRequest")
            ?: if (intent.action ==
                ACTION_EXPAND_PLAYBACK
            ) {
                android.os.SystemClock.elapsedRealtimeNanos()
            } else {
                0L
            }
        systemService.initialize(activity = this@MainActivity)
        mediaOperationsService.initialize(activity = this@MainActivity)

        splashScreen.setKeepOnScreenCondition {
            viewModel.state.value is MainActivityUiState.Loading
        }

        darkSystemBars = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT,
                detectDarkMode = { darkSystemBars },
            ),
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = Color.TRANSPARENT,
                darkScrim = Color.TRANSPARENT,
                detectDarkMode = { darkSystemBars },
            ),
        )
        setContent {
            val state by viewModel.state.collectAsStateWithLifecycle()
            val playerPreferences by viewModel.playerPreferences.collectAsStateWithLifecycle()
            val shouldUseDarkTheme = shouldUseDarkTheme(state = state)
            val dynamicColor = shouldUseDynamicTheming(state = state)
            val typography = typographyStyle(state)

            NextPlayerTheme(
                darkTheme = shouldUseDarkTheme,
                highContrastDarkTheme = shouldUseHighContrastDarkTheme(state = state),
                dynamicColor = dynamicColor,
                typographyStyle = typography,
            ) {
                SyncPinnedPlaylistShortcuts(viewModel)
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    val preferences = (state as? MainActivityUiState.Success)?.preferences
                    val navState = rememberTopLevelNavState()
                    val useDarkSystemBars = shouldUseDarkTheme ||
                        navState.currentStack.lastOrNull() == CustomizeControlsRoute

                    LaunchedEffect(useDarkSystemBars) {
                        darkSystemBars = useDarkSystemBars
                        WindowCompat.getInsetsController(
                            window,
                            window.decorView,
                        ).apply {
                            isAppearanceLightStatusBars = !useDarkSystemBars
                            isAppearanceLightNavigationBars = !useDarkSystemBars
                        }
                    }
                    var playbackExpanded by remember { mutableStateOf(false) }
                    val hasInAppBackDestination =
                        navState.hasInAppBackDestination || playbackExpanded
                    LaunchedEffect(hasInAppBackDestination) {
                        colorOsPredictiveBack.setInAppBackDestination(hasInAppBackDestination)
                    }

                    LaunchedEffect(key1 = pendingPlaylistId) {
                        pendingPlaylistId?.let { playlistId ->
                            navState.openPlaylist(playlistId = playlistId)
                            pendingPlaylistId = null
                        }
                    }

                    val mediaStack = navState.backStacks.getValue(TopLevelDestination.MEDIA.route)
                    val playlistStack = navState.backStacks.getValue(
                        TopLevelDestination.PLAYLISTS.route,
                    )
                    val networkStack = navState.backStacks.getValue(
                        TopLevelDestination.NETWORK.route,
                    )
                    val moreStack = navState.backStacks.getValue(TopLevelDestination.MORE.route)

                    val provider = entryProvider {
                        mediaNavGraph(
                            context = this@MainActivity,
                            backStack = mediaStack,
                        )
                        playlistNavGraph(
                            context = this@MainActivity,
                            backStack = playlistStack,
                        )
                        networkNavGraph(
                            context = this@MainActivity,
                            backStack = networkStack,
                        )
                        moreNavGraph(
                            context = this@MainActivity,
                            backStack = moreStack,
                        )
                        settingsNavGraph(
                            backStack = navState.currentStack,
                            dynamicColor = dynamicColor,
                            typographyStyle = typography,
                        )
                    }

                    NavigationLayout(
                        state = navState,
                        bottomBarStyle = preferences?.bottomBarStyle ?: BottomBarStyle.FLOATING,
                        useBottomBarBlur = preferences?.useBottomBarBlur == true,
                        miniPlayerProgressStyle =
                            preferences?.miniPlayerProgressStyle ?: MiniPlayerProgressStyle.DEFAULT,
                        nowPlayingSeekbarStyle =
                            preferences?.nowPlayingSeekbarStyle ?: SeekbarStyle.WAVY,
                        expansionRequest = playbackExpansionRequest,
                        playerPreferences = playerPreferences,
                        onPlayerExpandedChanged = { playbackExpanded = it },
                    ) { layoutPaddingValues ->
                        val layoutDirection = LocalLayoutDirection.current
                        val railPadding = layoutPaddingValues.calculateStartPadding(
                            LocalLayoutDirection.current,
                        )
                        val currentRailPadding = rememberUpdatedState(railPadding)
                        val navigationInsetsDecorator = remember(navState) {
                            NavEntryDecorator<NavKey> { entry ->
                                val topLevel = navState.topLevelContentKeys.contains(
                                    entry.contentKey,
                                )
                                // Reserve space per entry without resizing the animated display.
                                Box(
                                    navState.navigationTransitionModifier(entry).thenIf(
                                        topLevel,
                                    ) {
                                        padding(start = currentRailPadding.value)
                                            .consumeWindowInsets(
                                                WindowInsets.displayCutout.only(
                                                    WindowInsetsSides.Start,
                                                ),
                                            )
                                    },
                                ) {
                                    entry.Content()
                                }
                            }
                        }
                        CompositionLocalProvider(
                            LocalNavigationBottomPadding provides
                                layoutPaddingValues.calculateBottomPadding(),
                            LocalVideoTitleLineLimit provides
                                (preferences?.videoTitleLineLimit ?: VideoTitleLineLimit.TWO),
                            LocalVideoTitleEllipsis provides
                                (preferences?.videoTitleEllipsis ?: VideoTitleEllipsis.END),
                        ) {
                            NavDisplay(
                                entries = navState.rememberEntries(
                                    entryProvider = provider,
                                    entryDecorator = navigationInsetsDecorator,
                                ),
                                onBack = { navState.goBack() },
                                transitionSpec = {
                                    navState.navigationTransition(
                                        initialState = initialState,
                                        targetState = targetState,
                                        layoutDirection = layoutDirection,
                                    )
                                },
                                popTransitionSpec = {
                                    navState.navigationTransition(
                                        initialState = initialState,
                                        targetState = targetState,
                                        layoutDirection = layoutDirection,
                                    )
                                },
                                predictivePopTransitionSpec = {
                                    navState.navigationTransition(
                                        initialState = initialState,
                                        targetState = targetState,
                                        layoutDirection = layoutDirection,
                                        isPredictive = true,
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }
    }
    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(
            isInMultiWindowMode,
            newConfig,
        )
        colorOsPredictiveBack.update()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong(
            "playbackExpansionRequest",
            playbackExpansionRequest,
        )
        super.onSaveInstanceState(outState)
    }
}

@Composable
fun NavigationLayout(
    modifier: Modifier = Modifier,
    state: TopLevelNavState,
    expansionRequest: Long = 0,
    playerPreferences: PlayerPreferences = PlayerPreferences(),
    windowSizeClass: WindowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass,
    bottomBarStyle: BottomBarStyle = BottomBarStyle.FLOATING,
    useBottomBarBlur: Boolean = false,
    miniPlayerProgressStyle: MiniPlayerProgressStyle = MiniPlayerProgressStyle.DEFAULT,
    nowPlayingSeekbarStyle: SeekbarStyle = SeekbarStyle.WAVY,
    onPlayerExpandedChanged: (Boolean) -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val isTv = LocalContext.current.isTelevision
    val density = LocalDensity.current
    var railWidth by remember(density) { mutableStateOf(0.dp) }
    val contentFocusRequester = remember { FocusRequester() }
    val miniPlayerFocusRequester = remember { FocusRequester() }
    var miniPlayerVisible by remember { mutableStateOf(false) }
    var playerExpanded by remember { mutableStateOf(false) }
    var compactHeight by remember { mutableStateOf(0.dp) }
    var navigationHeight by remember { mutableStateOf(0.dp) }
    val hiddenOwners = remember { mutableStateMapOf<Any, Boolean>() }
    val setOverlayHidden = remember {
        { owner: Any, hidden: Boolean ->
            if (hidden) hiddenOwners[owner] = true else hiddenOwners.remove(owner)
            Unit
        }
    }
    val overlayHidden = hiddenOwners.isNotEmpty()
    val showNavRail = windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
    )
    val showNavigation =
        state.currentStack.lastOrNull()?.let { state.topLevelContentKeys.contains(element = it) } ==
            true
    val showBottomBar = showNavigation && !showNavRail

    val systemBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val navigationExtent by animateDpAsState(
        if (showNavigation && showBottomBar) navigationHeight else systemBottom,
        tween(220),
        label = "playback_navigation_extent",
    )
    val railExtent by animateDpAsState(
        if (showNavRail && showNavigation) railWidth else 0.dp,
        tween(220),
        label = "playback_rail_extent",
    )
    val navigationVisibility = (
        (navigationExtent - systemBottom) /
            (navigationHeight - systemBottom).coerceAtLeast(1.dp)
        ).coerceIn(
        0f,
        1f,
    )
    val hazeState = if (useBottomBarBlur &&
        (showBottomBar || (!showNavRail && navigationVisibility > 0f))
    ) {
        rememberBottomBarHazeState()
    } else {
        null
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = modifier.thenIf(playerExpanded) {
                semantics { hideFromAccessibility() }.focusProperties {
                    onEnter = { cancelFocusChange() }
                }.focusGroup()
            },
            bottomBar = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(compactHeight))
                    Box(
                        Modifier.height(navigationExtent)
                            .graphicsLayer {
                                val headroom = NavigationShadowHeadroom * navigationVisibility
                                alpha = if (navigationVisibility > 0f) 1f else 0f
                                // Include the shadow in the layer's damage and compositing bounds.
                                outsets = LayerOutsets(top = headroom)
                                shape = TopOverflowShape(headroom)
                                clip = true
                            },
                    ) {
                        Box(
                            Modifier.wrapContentHeight(
                                Alignment.Bottom,
                                unbounded = true,
                            )
                                .onSizeChanged {
                                    navigationHeight =
                                        with(density) { it.height.toDp() }
                                }
                                .graphicsLayer {
                                    translationY = size.height * (1f - navigationVisibility)
                                }
                                .thenIf(!showNavigation || !showBottomBar) {
                                    semantics { hideFromAccessibility() }
                                        .focusProperties { onEnter = { cancelFocusChange() } }
                                },
                        ) {
                            if (!showNavRail) {
                                NextNavigationBar(
                                    state = state,
                                    style = bottomBarStyle,
                                    hazeState = hazeState,
                                )
                            }
                        }
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentWindowInsets = WindowInsets(0.dp),
            content = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(hazeState?.let { Modifier.hazeSource(it) } ?: Modifier)
                        .thenIf(condition = isTv) {
                            // Full-height content groups overlap these controls.
                            // Route focus explicitly between content and the controls.
                            focusRequester(focusRequester = contentFocusRequester)
                                .focusProperties {
                                    onExit = {
                                        if (requestedFocusDirection == FocusDirection.Down &&
                                            miniPlayerVisible
                                        ) {
                                            miniPlayerFocusRequester.requestFocus()
                                        }
                                    }
                                }
                                .focusGroup()
                        },
                ) {
                    CompositionLocalProvider(
                        LocalPlaybackOverlayHiddenSetter provides setOverlayHidden,
                    ) {
                        content(
                            PaddingValues(
                                start = railExtent,
                                bottom = it.calculateBottomPadding(),
                            ),
                        )
                    }
                }
            },
        )
        if (showNavRail) {
            Box(Modifier.width(railExtent).fillMaxHeight().clipToBounds()) {
                NextNavigationRail(
                    state = state,
                    modifier = Modifier.wrapContentWidth(
                        Alignment.Start,
                        unbounded = true,
                    )
                        .onSizeChanged { railWidth = with(density) { it.width.toDp() } }
                        .thenIf(!showNavigation || playerExpanded) {
                            semantics { hideFromAccessibility() }
                                .focusProperties { onEnter = { cancelFocusChange() } }
                        },
                )
            }
        }
        PlaybackOverlay(
            modifier = Modifier.fillMaxSize(),
            compactBottom = navigationExtent,
            compactStart = railExtent,
            hidden = overlayHidden,
            expansionRequest = expansionRequest,
            playerPreferences = playerPreferences,
            miniPlayerProgressStyle = miniPlayerProgressStyle,
            nowPlayingSeekbarStyle = nowPlayingSeekbarStyle,
            focusRequester = miniPlayerFocusRequester,
            compactModifier = Modifier.focusProperties {
                if (isTv) {
                    up = contentFocusRequester
                }
            },
            onCompactHeightChanged = { compactHeight = it },
            onVisibilityChanged = { miniPlayerVisible = it },
            onExpandedChanged = {
                playerExpanded = it
                onPlayerExpandedChanged(it)
            },
        )
    }
}

/**
 * Returns `true` if dark theme should be used, as a function of the [state] and the
 * current system context.
 */
@Composable
fun shouldUseDarkTheme(state: MainActivityUiState): Boolean = when (state) {
    MainActivityUiState.Loading -> isSystemInDarkTheme()

    is MainActivityUiState.Success -> when (state.preferences.themeConfig) {
        ThemeConfig.SYSTEM -> isSystemInDarkTheme()
        ThemeConfig.OFF -> false
        ThemeConfig.ON -> true
    }
}

@Composable
fun shouldUseHighContrastDarkTheme(state: MainActivityUiState): Boolean = when (state) {
    MainActivityUiState.Loading -> false
    is MainActivityUiState.Success -> state.preferences.useHighContrastDarkTheme
}

/**
 * Returns `true` if the dynamic color is disabled, as a function of the [state].
 */
@Composable
fun shouldUseDynamicTheming(state: MainActivityUiState): Boolean = when (state) {
    MainActivityUiState.Loading -> false
    is MainActivityUiState.Success -> state.preferences.useDynamicColors
}

internal fun typographyStyle(state: MainActivityUiState): TypographyStyle = when (state) {
    MainActivityUiState.Loading -> TypographyStyle.EXPRESSIVE
    is MainActivityUiState.Success -> state.preferences.typographyStyle
}

private val NavigationShadowHeadroom = 16.dp

/** Clips like a rectangle but leaves [overflow] above it, so a child's shadow is not cut off. */
private class TopOverflowShape(private val overflow: Dp) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = Outline.Rectangle(
        Rect(
            0f,
            -with(density) { overflow.toPx() },
            size.width,
            size.height,
        ),
    )
}
