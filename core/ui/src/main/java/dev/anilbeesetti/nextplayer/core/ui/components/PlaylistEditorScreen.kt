package dev.anilbeesetti.nextplayer.core.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import dev.anilbeesetti.nextplayer.core.model.M3UPlaylistItem
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistIcon
import dev.anilbeesetti.nextplayer.core.model.PlaylistIconShape
import dev.anilbeesetti.nextplayer.core.model.Video
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import kotlinx.coroutines.CancellationException

// Match the visible Add button, including its touch target inset.
private val PlaylistEditorTopPadding = 17.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaylistEditorScreen(
    isSaving: Boolean,
    onDismissRequest: () -> Unit,
    onSubmit: (String, PlaylistArtwork?, List<String>) -> Unit,
    videos: List<Video>,
    initialVideoUris: List<String> = emptyList(),
    error: String? = null,
    canCreate: Boolean = true,
    initialName: String = "",
    importedItems: List<M3UPlaylistItem>? = null,
    isEditing: Boolean = false,
    initialArtwork: PlaylistArtwork? = null,
    collageVideoUris: List<String> = emptyList(),
) {
    var pickingVideos by rememberSaveable { mutableStateOf(false) }
    var selectedUris by rememberSaveable {
        mutableStateOf(ArrayList(initialVideoUris.distinct()))
    }
    val searchState = rememberTextFieldState()
    val formScrollState = rememberScrollState()
    var name by rememberSaveable { mutableStateOf(initialName) }
    var mode by rememberSaveable {
        mutableStateOf(
            when (initialArtwork) {
                is PlaylistArtwork.Image -> ArtworkMode.IMAGE
                is PlaylistArtwork.Icon -> ArtworkMode.ICON
                null -> ArtworkMode.DEFAULT
            },
        )
    }
    var thumbnail by rememberSaveable {
        mutableStateOf((initialArtwork as? PlaylistArtwork.Image)?.thumbnail)
    }
    var iconArtwork by rememberSerializable {
        mutableStateOf(
            initialArtwork as? PlaylistArtwork.Icon ?: PlaylistArtwork.Icon(
                icon = PlaylistIcon.MUSIC,
                shape = PlaylistIconShape.CIRCLE,
            ),
        )
    }
    var imageFailed by rememberSaveable { mutableStateOf(false) }
    var pendingImage by rememberSaveable { mutableStateOf<String?>(null) }
    var coverBitmap by remember(pendingImage) { mutableStateOf<Bitmap?>(null) }
    val isReadingImage = pendingImage != null && coverBitmap == null
    val artwork = when (mode) {
        ArtworkMode.DEFAULT -> null
        ArtworkMode.IMAGE -> thumbnail?.let { PlaylistArtwork.Image(it) }
        ArtworkMode.ICON -> iconArtwork
    }
    val canSubmit = canCreate && !isSaving && !isReadingImage &&
        name.isNotBlank() && (mode == ArtworkMode.DEFAULT || artwork != null)
    val goBack = {
        if (pickingVideos) pickingVideos = false else onDismissRequest()
    }
    val resolver = LocalContext.current.contentResolver
    val imagePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                imageFailed = false
                pendingImage = uri.toString()
            }
        }
    LaunchedEffect(pendingImage) {
        val uri = pendingImage ?: return@LaunchedEffect
        try {
            coverBitmap = loadPlaylistCover(
                resolver,
                Uri.parse(uri),
            )
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            imageFailed = true
            pendingImage = null
        }
    }

    PlaylistEditorDialog(
        onDismissRequest = {
            if (pendingImage != null) {
                pendingImage = null
            } else if (!isSaving) {
                goBack()
            }
        },
    ) {
        val lightBars = MaterialTheme.colorScheme.surfaceContainer.luminance() > 0.5f
        val titleColor = if (lightBars) Color.Black else MaterialTheme.colorScheme.onSurface
        val bitmap = coverBitmap
        if (bitmap != null) {
            EditPlaylistCover(
                bitmap = bitmap,
                onBack = { pendingImage = null },
                onDone = {
                    thumbnail = it
                    pendingImage = null
                },
            )
            return@PlaylistEditorDialog
        }
        val focusManager = LocalFocusManager.current
        val advance = {
            if (canSubmit) {
                focusManager.clearFocus(force = true)
                pickingVideos = true
            }
        }
        val submit = {
            focusManager.clearFocus(force = true)
            onSubmit(
                name.trim(),
                artwork,
                selectedUris.toList(),
            )
        }
        val keyboardVisible = WindowInsets.isImeVisible
        Scaffold(
            modifier = Modifier.fillMaxSize().imePadding(),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            topBar = {
                NextTopAppBar(
                    title = {
                        Text(
                            text = stringResource(
                                when {
                                    importedItems != null -> R.string.playlist_review
                                    isEditing -> R.string.edit_playlist
                                    else -> R.string.create_playlist
                                },
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = nextTopAppBarTitleStyle,
                            color = titleColor,
                        )
                    },
                    navigationIcon = {
                        FilledTonalIconButton(
                            onClick = goBack,
                            enabled = !isSaving,
                            modifier = Modifier.tvFocusRing(),
                        ) {
                            Icon(
                                imageVector = if (pickingVideos) {
                                    NextIcons.ArrowBack
                                } else {
                                    NextIcons.Close
                                },
                                contentDescription = stringResource(
                                    if (pickingVideos) R.string.navigate_up else R.string.cancel,
                                ),
                            )
                        }
                    },
                )
            },
            floatingActionButton = {
                if (!keyboardVisible) {
                    val colors = MaterialTheme.colorScheme
                    Button(
                        onClick = {
                            if (isEditing || pickingVideos) {
                                submit()
                            } else {
                                advance()
                            }
                        },
                        enabled = canSubmit,
                        modifier = Modifier.padding(end = 8.dp).heightIn(min = 56.dp).tvFocusRing(),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 3.dp,
                            disabledElevation = 2.dp,
                        ),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.tertiaryContainer,
                            contentColor = colors.onTertiaryContainer,
                            disabledContainerColor = colors.surfaceContainerHighest,
                            disabledContentColor = colors.onSurfaceVariant.copy(alpha = 0.38f),
                        ),
                    ) {
                        Icon(
                            imageVector = if (isEditing || pickingVideos) {
                                NextIcons.Check
                            } else {
                                NextIcons.ArrowForward
                            },
                            contentDescription = null,
                        )
                        Text(
                            text = stringResource(
                                when {
                                    isSaving -> R.string.saving_playlist
                                    isEditing -> R.string.save
                                    pickingVideos -> R.string.create
                                    else -> R.string.playlist_next
                                },
                            ),
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            },
        ) { padding ->
            val contentPadding = padding.copy(bottom = 0.dp)
            val bottomScrollPadding = if (keyboardVisible) {
                4.dp
            } else {
                80.dp + padding.calculateBottomPadding()
            }
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    .consumeWindowInsets(contentPadding)
                    .clip(NextListBackgroundShape)
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.TopCenter,
            ) {
                val contentModifier = Modifier.widthIn(max = 520.dp).fillMaxWidth()
                if (pickingVideos && importedItems != null) {
                    ImportedPlaylistPreview(
                        items = importedItems,
                        error = error,
                        bottomContentPadding = bottomScrollPadding,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    return@BoxWithConstraints
                }
                if (pickingVideos) {
                    PlaylistVideoPicker(
                        videos = videos,
                        selectedUris = selectedUris,
                        onToggle = { uri ->
                            selectedUris = ArrayList(selectedUris).apply {
                                if (!remove(uri)) add(uri)
                            }
                        },
                        searchState = searchState,
                        enabled = !isSaving,
                        error = error,
                        bottomContentPadding = bottomScrollPadding,
                        modifier = contentModifier,
                        searchTopPadding = PlaylistEditorTopPadding,
                    )
                    return@BoxWithConstraints
                }
                val previewSize = minOf(
                    180.dp,
                    maxHeight * 0.32f,
                )
                Column(
                    modifier = contentModifier.padding(
                        start = 24.dp,
                        top = PlaylistEditorTopPadding,
                        end = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val previewShape = when (mode) {
                        ArtworkMode.DEFAULT -> MaterialTheme.shapes.extraLarge
                        ArtworkMode.IMAGE -> RoundedCornerShape(32.dp)
                        ArtworkMode.ICON -> RectangleShape
                    }
                    val previewColor = when (mode) {
                        ArtworkMode.DEFAULT -> MaterialTheme.colorScheme.surfaceContainerHigh
                        ArtworkMode.IMAGE -> MaterialTheme.colorScheme.surfaceContainerHighest
                        ArtworkMode.ICON -> Color.Transparent
                    }
                    val imageAction = stringResource(R.string.playlist_choose_image)
                    Surface(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        shape = previewShape,
                        color = previewColor,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(previewSize)
                                .clip(previewShape)
                                .then(
                                    if (mode == ArtworkMode.IMAGE && thumbnail == null) {
                                        Modifier
                                            .semantics { contentDescription = imageAction }
                                            .tvFocusRing(shape = previewShape)
                                            .clickable(
                                                enabled = !isSaving && !isReadingImage,
                                                onClickLabel = imageAction,
                                                role = Role.Button,
                                            ) { imagePicker.launch("image/*") }
                                    } else {
                                        Modifier
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            when (mode) {
                                ArtworkMode.DEFAULT -> if (collageVideoUris.isEmpty()) {
                                    Icon(
                                        imageVector = Icons.Rounded.GridView,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.fillMaxSize(0.45f),
                                    )
                                } else {
                                    PlaylistArtworkImage(
                                        artwork = null,
                                        collageVideoUris = collageVideoUris,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }

                                ArtworkMode.IMAGE -> if (thumbnail != null) {
                                    PlaylistArtworkImage(
                                        artwork = artwork,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AddPhotoAlternate,
                                            contentDescription = null,
                                            modifier = Modifier.size(
                                                minOf(
                                                    56.dp,
                                                    previewSize * 0.3f,
                                                ),
                                            ),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = imageAction,
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                    }
                                }

                                ArtworkMode.ICON -> PlaylistIconArtwork(
                                    artwork = iconArtwork,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                    if (mode == ArtworkMode.IMAGE && thumbnail != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = { imagePicker.launch("image/*") },
                                enabled = !isSaving && !isReadingImage,
                                modifier = Modifier.weight(1f).heightIn(min = 40.dp).tvFocusRing(),
                                contentPadding = PaddingValues(
                                    horizontal = 16.dp,
                                    vertical = 8.dp,
                                ),
                            ) {
                                Icon(
                                    Icons.Rounded.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.playlist_change_image),
                                    modifier = Modifier.padding(start = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Button(
                                onClick = {
                                    thumbnail = null
                                    imageFailed = false
                                },
                                enabled = !isSaving && !isReadingImage,
                                modifier = Modifier.weight(1f).heightIn(min = 40.dp).tvFocusRing(),
                                contentPadding = PaddingValues(
                                    horizontal = 16.dp,
                                    vertical = 8.dp,
                                ),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError,
                                ),
                            ) {
                                Icon(
                                    NextIcons.Delete,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.remove),
                                    modifier = Modifier.padding(start = 8.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (mode == ArtworkMode.DEFAULT) {
                        Text(
                            text = stringResource(R.string.playlist_auto_collage),
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(formScrollState)
                            .padding(
                                top = 4.dp,
                                bottom = bottomScrollPadding,
                            ),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        NextOutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(text = stringResource(R.string.playlist_name)) },
                            singleLine = true,
                            enabled = !isSaving,
                            shape = MaterialTheme.shapes.large,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = if (isEditing) ImeAction.Done else ImeAction.Next,
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { advance() },
                                onDone = { if (isEditing && canSubmit) submit() },
                            ),
                        )
                        if (isEditing && error != null) {
                            Text(
                                text = error,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.playlist_artwork),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            ConnectedSingleChoiceButtonGroup(
                                options = ArtworkMode.entries,
                                selectedOption = mode,
                                onSelect = { mode = it },
                                label = { stringResource(it.labelRes) },
                                enabled = !isSaving && !isReadingImage,
                            )
                        }
                        when (mode) {
                            ArtworkMode.DEFAULT -> Unit

                            ArtworkMode.IMAGE -> {
                                if (isReadingImage) {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (imageFailed) {
                                    Text(
                                        text = stringResource(R.string.playlist_image_load_failed),
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }

                            ArtworkMode.ICON -> PlaylistIconOptions(
                                artwork = iconArtwork,
                                enabled = !isSaving,
                                onChange = { iconArtwork = it },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistEditorDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val colors = MaterialTheme.colorScheme
        val lightStatusBar = colors.surfaceContainer.luminance() > 0.5f
        val lightNavigationBar = colors.background.luminance() > 0.5f
        SideEffect {
            if (window != null) {
                window.setWindowAnimations(0)
                window.setDimAmount(0f)
                WindowCompat.getInsetsController(
                    window,
                    window.decorView,
                ).apply {
                    isAppearanceLightStatusBars = lightStatusBar
                    isAppearanceLightNavigationBars = lightNavigationBar
                }
            }
        }
        AnimatedVisibility(
            visibleState = remember { MutableTransitionState(false).apply { targetState = true } },
            enter = slideInVertically { height -> height },
        ) {
            content()
        }
    }
}

private enum class ArtworkMode(val labelRes: Int) {
    DEFAULT(R.string.playlist_artwork_default),
    IMAGE(R.string.playlist_artwork_image),
    ICON(R.string.playlist_artwork_icon),
}
