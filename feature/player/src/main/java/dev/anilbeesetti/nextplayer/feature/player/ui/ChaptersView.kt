package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.media3.extractor.metadata.Chapter
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.NextSegmentedListItem
import dev.anilbeesetti.nextplayer.feature.player.extensions.formatted
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BoxScope.ChaptersView(
    show: Boolean,
    chapters: List<Chapter>,
    videoSource: String?,
    currentChapterIndex: Int,
    onChapterSelected: (Chapter) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    OverlayView(
        show = show,
        title = stringResource(R.string.chapters),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val thumbnailWidth = min(
                100.dp,
                maxWidth * 0.25f,
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                state = rememberLazyListState(
                    initialFirstVisibleItemIndex = currentChapterIndex.coerceAtLeast(
                        minimumValue = 0,
                    ),
                ),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(
                    items = chapters,
                    key = { _, chapter ->
                        chapter.startTimeMs
                    },
                ) { index, chapter ->
                    NextSegmentedListItem(
                        modifier = Modifier.fillMaxWidth().semantics { role = Role.Button },
                        selected = index == currentChapterIndex,
                        isFirstItem = index == 0,
                        isLastItem = index == chapters.lastIndex,
                        colors = ListItemDefaults.segmentedColors(
                            selectedContainerColor = colors.secondaryContainer,
                            selectedContentColor = colors.onSecondaryContainer,
                        ),
                        contentPadding = PaddingValues(
                            horizontal = 16.dp,
                            vertical = 12.dp,
                        ),
                        leadingContent = {
                            PlayerVideoThumbnail(
                                videoSource = videoSource,
                                frameTimeMillis = chapter.startTimeMs,
                                modifier = Modifier.width(thumbnailWidth),
                            )
                        },
                        content = {
                            Text(
                                text = chapter.titleOrDefault(index = index),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        supportingContent = {
                            Text(text = chapter.startTimeMs.milliseconds.formatted())
                        },
                        onClick = { onChapterSelected(chapter) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun Chapter.titleOrDefault(index: Int): String =
    title?.value?.takeIf { it.isNotBlank() } ?: stringResource(
        R.string.chapter_number,
        index + 1,
    )
