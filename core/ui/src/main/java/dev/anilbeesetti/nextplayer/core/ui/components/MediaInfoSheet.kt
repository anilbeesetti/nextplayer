package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.common.Utils
import dev.anilbeesetti.nextplayer.core.common.extensions.isTelevision
import dev.anilbeesetti.nextplayer.core.model.MediaInfo
import dev.anilbeesetti.nextplayer.core.ui.R
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaInfoSheet(mediaInfo: MediaInfo, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.statusBarsPadding(),
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(
                SheetValue.Hidden,
                SheetValue.Expanded,
            ),
        ),
        contentWindowInsets = {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.info),
                style = MaterialTheme.typography.headlineMediumEmphasized,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = mediaInfo.video.displayName,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        MediaInfoContent(
            mediaInfo = mediaInfo,
            modifier = Modifier
                .weight(
                    weight = 1f,
                    fill = false,
                )
                .fillMaxWidth(),
        )
    }
}

@Composable
private fun MediaInfoContent(mediaInfo: MediaInfo, modifier: Modifier) {
    val context = LocalContext.current
    val isTv = remember { context.isTelevision }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }

    // Keep the read-only metadata scrollable with the D-pad on TV.
    if (isTv) {
        LaunchedEffect(key1 = Unit) { runCatching { focusRequester.requestFocus() } }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .verticalScroll(state = scrollState)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
            .padding(
                start = 16.dp,
                end = 16.dp,
                bottom = 16.dp,
            )
            .thenIf(condition = isTv) {
                focusRequester(focusRequester = focusRequester)
                    .focusable()
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                        val amount =
                            (scrollState.viewportSize * 0.8f).takeIf { it > 0f } ?: 400f
                        when (event.key) {
                            Key.DirectionDown -> if (scrollState.canScrollForward) {
                                scope.launch { scrollState.animateScrollBy(value = amount) }
                                true
                            } else {
                                false
                            }

                            Key.DirectionUp -> if (scrollState.canScrollBackward) {
                                scope.launch {
                                    scrollState.animateScrollBy(value = -amount)
                                }
                                true
                            } else {
                                false
                            }

                            else -> false
                        }
                    }
            },
    ) {
        MediaInfoSection(title = stringResource(R.string.general_name)) {
            MediaInfoCard {
                MediaInfoText(
                    title = stringResource(id = R.string.file),
                    subText = mediaInfo.video.nameWithExtension,
                )
                MediaInfoText(
                    title = stringResource(id = R.string.location),
                    subText = mediaInfo.video.parentPath,
                )
                MediaInfoText(
                    title = stringResource(id = R.string.size),
                    subText = mediaInfo.video.formattedFileSize,
                )
                MediaInfoText(
                    title = stringResource(id = R.string.duration),
                    subText = mediaInfo.video.formattedDuration,
                )
                mediaInfo.video.format?.let {
                    MediaInfoText(
                        title = stringResource(id = R.string.format),
                        subText = it,
                    )
                }
            }
        }
        mediaInfo.videoStream?.let { videoStream ->
            MediaInfoSection(title = stringResource(R.string.video)) {
                MediaInfoCard {
                    videoStream.title?.let {
                        MediaInfoText(
                            title = stringResource(id = R.string.title),
                            subText = it,
                        )
                    }
                    MediaInfoText(
                        title = stringResource(id = R.string.codec),
                        subText = videoStream.codecName,
                    )
                    if (videoStream.frameWidth > 0 && videoStream.frameHeight > 0) {
                        MediaInfoText(
                            title = stringResource(id = R.string.resolution),
                            subText = "${videoStream.frameWidth} x ${videoStream.frameHeight}",
                        )
                    }
                    if (videoStream.frameRate > 0) {
                        MediaInfoText(
                            title = stringResource(id = R.string.frame_rate),
                            subText = videoStream.frameRate.toInt().toString(),
                        )
                    }
                    Utils.formatBitrate(videoStream.bitRate)?.let {
                        MediaInfoText(
                            title = stringResource(id = R.string.bitrate),
                            subText = it,
                        )
                    }
                }
            }
        }
        if (mediaInfo.audioStreams.isNotEmpty()) {
            MediaInfoSection(title = stringResource(R.string.audio)) {
                mediaInfo.audioStreams.forEachIndexed { index, audioStream ->
                    MediaInfoCard {
                        if (mediaInfo.audioStreams.size > 1) {
                            MediaInfoTrackHeading(
                                title = "${stringResource(R.string.audio_track)} #${index + 1}",
                            )
                        }
                        audioStream.title?.let {
                            MediaInfoText(
                                title = stringResource(id = R.string.title),
                                subText = it,
                            )
                        }
                        MediaInfoText(
                            title = stringResource(id = R.string.codec),
                            subText = audioStream.codecName,
                        )
                        if (audioStream.sampleRate > 0) {
                            MediaInfoText(
                                title = stringResource(id = R.string.sample_rate),
                                subText = "${audioStream.sampleRate} Hz",
                            )
                        }
                        MediaInfoText(
                            title = stringResource(id = R.string.sample_format),
                            subText = audioStream.sampleFormat.orEmpty(),
                        )
                        Utils.formatBitrate(audioStream.bitRate)?.let {
                            MediaInfoText(
                                title = stringResource(id = R.string.bitrate),
                                subText = it,
                            )
                        }
                        MediaInfoText(
                            title = stringResource(id = R.string.channels),
                            subText = audioStream.channelLayout
                                ?: audioStream.channels.takeIf { it > 0 }?.toString().orEmpty(),
                        )
                        Utils.formatLanguage(audioStream.language)?.let {
                            MediaInfoText(
                                title = stringResource(id = R.string.language),
                                subText = it,
                            )
                        }
                    }
                }
            }
        }
        if (mediaInfo.subtitleStreams.isNotEmpty()) {
            MediaInfoSection(title = stringResource(R.string.subtitle)) {
                mediaInfo.subtitleStreams.forEachIndexed { index, subtitleStream ->
                    MediaInfoCard {
                        if (mediaInfo.subtitleStreams.size > 1) {
                            MediaInfoTrackHeading(
                                title = "${stringResource(R.string.subtitle_track)} #${index + 1}",
                            )
                        }
                        subtitleStream.title?.let {
                            MediaInfoText(
                                title = stringResource(id = R.string.title),
                                subText = it,
                            )
                        }
                        MediaInfoText(
                            title = stringResource(id = R.string.codec),
                            subText = subtitleStream.codecName,
                        )
                        Utils.formatLanguage(subtitleStream.language)?.let {
                            MediaInfoText(
                                title = stringResource(id = R.string.language),
                                subText = it,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaInfoSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

@Composable
private fun MediaInfoCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun MediaInfoTrackHeading(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMediumEmphasized,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
private fun MediaInfoText(title: String, subText: String) {
    if (subText.isBlank()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .weight(0.4f)
                .alignByBaseline(),
        )
        Text(
            text = subText,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(0.6f)
                .alignByBaseline(),
        )
    }
}
