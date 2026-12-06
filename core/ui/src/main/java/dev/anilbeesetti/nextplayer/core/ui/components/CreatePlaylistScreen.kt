package dev.anilbeesetti.nextplayer.core.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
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
import dev.anilbeesetti.nextplayer.core.model.PlaylistArtwork
import dev.anilbeesetti.nextplayer.core.model.PlaylistIcon
import dev.anilbeesetti.nextplayer.core.model.PlaylistIconShape
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import kotlinx.coroutines.CancellationException

@Composable
fun CreatePlaylistScreen(
    title: String,
    isSaving: Boolean,
    onDismissRequest: () -> Unit,
    onCreate: (String, PlaylistArtwork?) -> Unit,
    error: String? = null,
    canCreate: Boolean = true,
    collageVideoUris: List<String> = emptyList(),
) {
    var name by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(ArtworkMode.DEFAULT) }
    var thumbnail by rememberSaveable { mutableStateOf<String?>(null) }
    var iconArtwork by rememberSerializable {
        mutableStateOf(
            PlaylistArtwork.Icon(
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

    Dialog(
        onDismissRequest = {
            if (pendingImage != null) {
                pendingImage = null
            } else if (!isSaving) {
                onDismissRequest()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val lightBars = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        val titleColor = if (lightBars) Color.Black else MaterialTheme.colorScheme.onSurface
        SideEffect {
            if (window != null) {
                WindowCompat.getInsetsController(
                    window,
                    window.decorView,
                ).apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }
        }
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
            return@Dialog
        }
        Scaffold(
            modifier = Modifier.fillMaxSize().imePadding(),
            topBar = {
                NextTopAppBar(
                    title = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                        )
                    },
                    navigationIcon = {
                        FilledTonalIconButton(
                            onClick = onDismissRequest,
                            enabled = !isSaving,
                            modifier = Modifier.tvFocusRing(),
                        ) {
                            Icon(
                                imageVector = NextIcons.Close,
                                contentDescription = stringResource(R.string.cancel),
                            )
                        }
                    },
                )
            },
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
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
                                .size(180.dp)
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
                                ArtworkMode.DEFAULT -> PlaylistCollage(
                                    videoUris = collageVideoUris,
                                    modifier = Modifier.fillMaxSize(),
                                )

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
                                            modifier = Modifier.size(56.dp),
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
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (canSubmit) {
                                    onCreate(
                                        name.trim(),
                                        artwork,
                                    )
                                }
                            },
                        ),
                    )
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
                    if (error != null) {
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    Button(
                        onClick = {
                            onCreate(
                                name.trim(),
                                artwork,
                            )
                        },
                        enabled = canSubmit,
                        modifier = Modifier.fillMaxWidth().tvFocusRing(),
                    ) {
                        Text(
                            text = stringResource(
                                if (isSaving) R.string.saving_playlist else R.string.create,
                            ),
                        )
                    }
                }
            }
        }
    }
}

private enum class ArtworkMode(val labelRes: Int) {
    DEFAULT(R.string.playlist_artwork_default),
    IMAGE(R.string.playlist_artwork_image),
    ICON(R.string.playlist_artwork_icon),
}
