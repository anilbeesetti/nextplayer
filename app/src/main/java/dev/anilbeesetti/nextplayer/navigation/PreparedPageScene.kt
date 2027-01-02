package dev.anilbeesetti.nextplayer.navigation

import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import kotlinx.coroutines.flow.first

private const val PREPARED_PAGE_KEY = "prepared-page"

/** Marks an entry whose first frame is too expensive to compose while the page slides in. */
internal val PreparedPageMetadata: Map<String, Any> = mapOf(PREPARED_PAGE_KEY to true)

/**
 * NavDisplay starts its transition clock before composing the destination, so a slow first frame
 * skips most of the slide. This strategy composes a marked page beyond the screen edge first and
 * only then lets the transition start.
 */
@Composable
internal fun rememberPreparedPageSceneStrategy(
    entries: List<NavEntry<NavKey>>,
): SceneStrategy<NavKey> {
    val destination = entries.last()
    // The initial destination is already on screen, so it has no transition to prepare for.
    var readyKey by remember { mutableStateOf(destination.contentKey) }
    val preparingKey = destination.contentKey.takeIf {
        destination.isPreparedPage && it != readyKey
    }
    SideEffect {
        if (preparingKey == null) readyKey = destination.contentKey
    }
    LaunchedEffect(preparingKey) {
        if (preparingKey != null) {
            // NavDisplay adds the overlay in the first frame, then composes and draws it.
            repeat(2) { withFrameNanos {} }
            readyKey = preparingKey
        }
    }
    return remember(preparingKey) { PreparedPageSceneStrategy(preparingKey) }
}

private val NavEntry<NavKey>.isPreparedPage: Boolean get() = PREPARED_PAGE_KEY in metadata

private class PreparedPageSceneStrategy(private val preparingKey: Any?) : SceneStrategy<NavKey> {
    override fun SceneStrategyScope<NavKey>.calculateScene(
        entries: List<NavEntry<NavKey>>,
    ): Scene<NavKey>? {
        val entry = entries.last()
        val previousEntries = entries.dropLast(1)
        return when {
            !entry.isPreparedPage -> null

            entry.contentKey == preparingKey && previousEntries.isNotEmpty() ->
                PreparingPageScene(
                    entry,
                    previousEntries,
                )

            else -> PreparedPageScene(
                entry,
                previousEntries,
            )
        }
    }
}

private data class PreparedPageScene(
    val entry: NavEntry<NavKey>,
    override val previousEntries: List<NavEntry<NavKey>>,
) : Scene<NavKey> {
    override val key: Any = entry.contentKey
    override val entries = listOf(entry)

    // Keep the full size while the overlay holds the entry, so both slide the same distance.
    override val content: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize()) { entry.Content() }
    }
}

/**
 * Holds the page while it is prepared and until its slide settles. Moving the entry into
 * [PreparedPageScene] recomposes all of it, so that must not happen during the slide.
 */
private data class PreparingPageScene(
    val entry: NavEntry<NavKey>,
    override val previousEntries: List<NavEntry<NavKey>>,
) : OverlayScene<NavKey> {
    override val key: Any = entry.contentKey
    override val entries = listOf(entry)
    override val overlaidEntries = previousEntries
    private var sceneTransition: Transition<Scene<NavKey>>? = null

    override val content: @Composable () -> Unit = {
        @Suppress("UNCHECKED_CAST")
        val scenes = LocalNavAnimatedContentScope.current.transition.parentTransition
            as Transition<Scene<NavKey>>
        SideEffect { sceneTransition = scenes }
        // Joining NavDisplay's transition keeps this in step with the page underneath.
        val offset = scenes.animateFloat(
            transitionSpec = { slideSpec(isPop = initialState.isPoppingTo(targetState)) },
            label = "prepared_page_offset",
        ) { scene -> if (scene.entries.lastOrNull()?.contentKey == entry.contentKey) 0f else 1f }
        Box(
            Modifier.fillMaxSize().graphicsLayer { translationX = offset.value * size.width },
        ) { entry.Content() }
    }

    override suspend fun onRemove() {
        val scenes = sceneTransition ?: return
        // Let NavDisplay retarget its transition before checking whether it has settled.
        withFrameNanos {}
        snapshotFlow { scenes.currentState == scenes.targetState }.first { it }
    }
}
