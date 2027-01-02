package dev.anilbeesetti.nextplayer.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PreparedPageSceneTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var backStack: NavBackStack<NavKey>
    private var compositions = 0
    private var disposals = 0
    private var recompositions = 0
    private var recompositionsWhileSliding = 0
    private var listX = 0f
    private var pageX = Float.NaN

    @Test
    fun pageIsReadyBeforeTheSlideStartsAndKeepsItsComposition() {
        showPages()
        composeRule.mainClock.autoAdvance = false
        navigate { add(Page) }

        var frames = 0
        while (pageX.isNaN() && frames++ < 10) advanceFrame()
        val width = composeRule.activity.window.decorView.width.toFloat()
        // A slow first composition delays the next frame, so the slide must not have started yet.
        advanceFrame()
        assertEquals(
            1,
            compositions,
        )
        assertEquals(
            width,
            pageX,
            1f,
        )
        assertEquals(
            0f,
            listX,
            0f,
        )

        recompositions = 0
        val positions = slidePositions()
        assertEquals(
            0,
            recompositionsWhileSliding,
        )
        assertTrue(
            "$positions",
            positions.count { it > 0f && it < width } >= 15,
        )
        assertTrue(
            "$positions",
            positions.zipWithNext().all { (from, to) -> to <= from },
        )
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("page").assertExists()
        composeRule.onNodeWithTag("list").assertDoesNotExist()
        assertEquals(
            0f,
            pageX,
            0f,
        )
        // Moving out of the overlay must not recreate the page.
        assertEquals(
            1 to 0,
            compositions to disposals,
        )

        navigate { removeLastIfNotRoot() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("page").assertDoesNotExist()
        composeRule.onNodeWithTag("list").assertExists()

        // The page is prepared again, rather than treated as the restored destination.
        pageX = Float.NaN
        navigate { add(Page) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("page").assertExists()
        assertEquals(
            2 to 1,
            compositions to disposals,
        )
    }

    @Test
    fun backDuringTheSlideReversesItWithoutJumping() {
        showPages()
        val width = composeRule.activity.window.decorView.width.toFloat()
        composeRule.mainClock.autoAdvance = false
        navigate { add(Page) }
        var frames = 0
        while (!(pageX < width * 0.5f) && frames++ < 60) advanceFrame()
        val turningPoint = pageX
        navigate { removeLastIfNotRoot() }

        val positions = listOf(turningPoint) + slidePositions()
        assertTrue(
            "$positions",
            positions.zipWithNext().all { (from, to) -> abs(to - from) < width * 0.25f },
        )
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("page").assertDoesNotExist()
        composeRule.onNodeWithTag("list").assertExists()
        assertEquals(
            1 to 1,
            compositions to disposals,
        )
    }

    @Test
    fun backBeforeTheSlideStartsKeepsTheCurrentPage() {
        showPages()
        composeRule.mainClock.autoAdvance = false
        navigate { add(Page) }
        advanceFrame()
        advanceFrame()
        navigate { removeLastIfNotRoot() }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("page").assertDoesNotExist()
        composeRule.onNodeWithTag("list").assertExists()
        assertEquals(
            0f,
            listX,
            0f,
        )
    }

    private fun slidePositions(): List<Float> = List(40) {
        advanceFrame()
        if (pageX > 0f) recompositionsWhileSliding = recompositions
        pageX
    }

    private fun advanceFrame() {
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
    }

    private fun navigate(change: NavBackStack<NavKey>.() -> Unit) {
        composeRule.runOnIdle { backStack.change() }
        composeRule.waitForIdle()
    }

    private fun showPages() {
        composeRule.setContent {
            val navState = rememberTopLevelNavState()
            backStack = navState.currentStack
            val layoutDirection = LocalLayoutDirection.current
            val provider = remember {
                entryProvider<NavKey> {
                    TopLevelDestination.entries.forEach { destination ->
                        entry(key = destination.route) {
                            Box(
                                Modifier.fillMaxSize().testTag("list")
                                    .onGloballyPositioned { listX = it.positionInRoot().x },
                            )
                        }
                    }
                    entry<Page>(metadata = PreparedPageMetadata) {
                        SideEffect { recompositions++ }
                        DisposableEffect(Unit) {
                            compositions++
                            onDispose { disposals++ }
                        }
                        Box(
                            Modifier.fillMaxSize().testTag("page")
                                .onGloballyPositioned { pageX = it.positionInRoot().x },
                        )
                    }
                }
            }
            val decorator = remember(navState) {
                NavEntryDecorator<NavKey> { entry ->
                    Box(navState.navigationTransitionModifier(entry)) { entry.Content() }
                }
            }
            val entries = navState.rememberEntries(
                entryProvider = provider,
                entryDecorator = decorator,
            )
            NavDisplay(
                entries = entries,
                sceneStrategies = listOf(rememberPreparedPageSceneStrategy(entries)),
                onBack = navState::goBack,
                transitionSpec = {
                    navState.navigationTransition(
                        initialState,
                        targetState,
                        layoutDirection,
                    )
                },
                popTransitionSpec = {
                    navState.navigationTransition(
                        initialState,
                        targetState,
                        layoutDirection,
                    )
                },
            )
        }
    }

    private data object Page : NavKey
}
