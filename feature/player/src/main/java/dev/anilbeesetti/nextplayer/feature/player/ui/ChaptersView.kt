package dev.anilbeesetti.nextplayer.feature.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.extractor.metadata.Chapter
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.feature.player.extensions.formatted
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun BoxScope.ChaptersView(
    show: Boolean,
    chapters: List<Chapter>,
    currentChapterIndex: Int,
    onChapterSelected: (Chapter) -> Unit,
) {
    OverlayView(
        show = show,
        title = stringResource(R.string.chapters),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().navigationBarsPadding().selectableGroup(),
            state = rememberLazyListState(
                initialFirstVisibleItemIndex = currentChapterIndex.coerceAtLeast(minimumValue = 0),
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
                TrackSelectorRow(
                    text = chapter.titleOrDefault(index = index),
                    description = chapter.startTimeMs.milliseconds.formatted(),
                    maxTitleLines = 2,
                    selected = index == currentChapterIndex,
                    isFirstItem = index == 0,
                    isLastItem = index == chapters.lastIndex,
                    onClick = { onChapterSelected(chapter) },
                )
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
