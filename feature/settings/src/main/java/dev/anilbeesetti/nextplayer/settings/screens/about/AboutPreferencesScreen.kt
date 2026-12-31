package dev.anilbeesetti.nextplayer.settings.screens.about

import android.content.ClipData
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.common.extensions.appIcon
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ClickablePreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTitle
import dev.anilbeesetti.nextplayer.core.ui.components.ListSectionTopSpacing
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.playbackScreenInsets
import dev.anilbeesetti.nextplayer.core.ui.components.rememberTvListFocusRequester
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusDown
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.theme.withExactExpressiveFontWeight
import dev.anilbeesetti.nextplayer.settings.PreferenceScreenBottomPadding
import kotlinx.coroutines.launch

private const val GITHUB_URL = "https://github.com/anilbeesetti/nextplayer"
private const val GITHUB_SPONSORS_URL = "https://github.com/sponsors/anilbeesetti"
private const val KOFI_URL = "https://ko-fi.com/anilbeesetti"
private const val PAYPAL_URL = "https://paypal.me/AnilBeesetti"
private const val UPI_ID = "anilbeesetti10@oksbi"

@Composable
fun AboutPreferencesScreen(viewModel: AboutPreferencesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AboutPreferencesScreenContent(
        state = state,
        onAction = viewModel::onAction,
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
private fun AboutPreferencesScreenContent(
    state: AboutPreferencesUiState,
    onAction: (AboutPreferencesAction) -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    val listFocusRequester = rememberTvListFocusRequester()
    Scaffold(
        contentWindowInsets = playbackScreenInsets(),
        topBar = {
            NextTopAppBar(
                title = stringResource(id = R.string.about_name),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = {
                            onAction(AboutPreferencesAction.NavigateUp)
                        },
                        modifier = Modifier.tvFocusDown(target = listFocusRequester),
                    ) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(id = R.string.navigate_up),
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(state = rememberScrollState())
                .tvListFocus(focusRequester = listFocusRequester)
                .padding(paddingValues = innerPadding)
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp)
                .padding(bottom = PreferenceScreenBottomPadding),
        ) {
            AboutApp(
                appVersion = state.appVersion,
                onGithubClick = {
                    uriHandler.openUriOrShowToast(
                        uri = GITHUB_URL,
                        context = context,
                    )
                },
                onLibrariesClick = { onAction(AboutPreferencesAction.OpenLibraries) },
            )
            ListSectionTitle(
                modifier = Modifier.padding(top = ListSectionTopSpacing),
                text = stringResource(id = R.string.donate),
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                ClickablePreferenceItem(
                    title = stringResource(R.string.github_sponsors),
                    description = stringResource(
                        R.string.support_the_developer_on,
                        stringResource(R.string.github_sponsors),
                    ),
                    icon = ImageVector.vectorResource(R.drawable.ic_github),
                    onClick = {
                        uriHandler.openUriOrShowToast(
                            uri = GITHUB_SPONSORS_URL,
                            context = context,
                        )
                    },
                    isFirstItem = true,
                )
                ClickablePreferenceItem(
                    title = stringResource(R.string.kofi),
                    description = stringResource(
                        R.string.support_the_developer_on,
                        stringResource(R.string.kofi),
                    ),
                    icon = ImageVector.vectorResource(R.drawable.ic_kofi),
                    onClick = {
                        uriHandler.openUriOrShowToast(
                            uri = KOFI_URL,
                            context = context,
                        )
                    },
                )
                ClickablePreferenceItem(
                    title = stringResource(R.string.paypal),
                    description = stringResource(
                        R.string.support_the_developer_on,
                        stringResource(R.string.paypal),
                    ),
                    icon = ImageVector.vectorResource(R.drawable.ic_paypal),
                    onClick = {
                        uriHandler.openUriOrShowToast(
                            uri = PAYPAL_URL,
                            context = context,
                        )
                    },
                )
                ClickablePreferenceItem(
                    title = stringResource(R.string.upi),
                    description = UPI_ID,
                    icon = ImageVector.vectorResource(R.drawable.ic_upi),
                    onClick = {
                        scope.launch {
                            clipboard.setClipEntry(
                                clipEntry = ClipEntry(
                                    ClipData.newPlainText(
                                        "text",
                                        UPI_ID,
                                    ),
                                ),
                            )
                            Toast.makeText(
                                context,
                                "copied to clipboard",
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                    isLastItem = true,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AboutApp(
    appVersion: String,
    modifier: Modifier = Modifier,
    onGithubClick: () -> Unit,
    onLibrariesClick: () -> Unit,
) {
    val context = LocalContext.current
    val appIcon = remember { context.appIcon()?.asImageBitmap() }

    val colors = MaterialTheme.colorScheme
    val surface = colors.surface
    val surfaceLuminance = surface.luminance()
    val textLuminance = minOf(
        colors.onSurface.luminance(),
        colors.onSurfaceVariant.luminance(),
    )
    val gradientColors = listOf(
        colors.primaryContainer,
        colors.tertiaryContainer,
    ).map { color ->
        if (surfaceLuminance < 0.5f) {
            color.forDarkAboutGradient(
                surface = surface,
                surfaceLuminance = surfaceLuminance,
                maxLuminance = (textLuminance + 0.05f) / 4.5f - 0.05f,
            )
        } else {
            color
        }
    }

    val transition = rememberInfiniteTransition()
    val fraction by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = 5_000,
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Reverse,
        ),
    )
    val cornerRadius = 24.dp
    val actionShapes = ButtonDefaults.shapes()

    Column(
        modifier = modifier
            .padding(horizontal = 8.dp)
            .drawWithCache {
                val gradient = Brush.radialGradient(
                    colors = gradientColors,
                    center = Offset.Zero,
                    radius = 800f,
                )
                val radius = CornerRadius(cornerRadius.toPx())

                onDrawBehind {
                    val progress = fraction
                    val x = size.width * (1f - progress)
                    val y = size.height * progress
                    // Move the cached shader while keeping the card bounds in place.
                    translate(
                        left = x,
                        top = y,
                    ) {
                        drawRoundRect(
                            brush = gradient,
                            topLeft = Offset(
                                x = -x,
                                y = -y,
                            ),
                            size = size,
                            cornerRadius = radius,
                        )
                    }
                }
            }
            .padding(all = 20.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            appIcon?.let {
                Image(
                    bitmap = it,
                    contentDescription = "App Logo",
                    modifier = Modifier.size(48.dp).clip(shape = CircleShape),
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(id = R.string.app_name),
                    style = MaterialTheme.typography.headlineSmallEmphasized
                        .copy(fontWeight = FontWeight.Bold)
                        .withExactExpressiveFontWeight(),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = appVersion,
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(
                        R.string.by,
                        stringResource(R.string.app_developer),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onLibrariesClick,
                shapes = actionShapes,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .tvFocusRing(shape = actionShapes.shape),
            ) {
                Text(
                    text = stringResource(R.string.libraries),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
            FilledTonalButton(
                onClick = onGithubClick,
                shapes = actionShapes,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .tvFocusRing(shape = actionShapes.shape),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_github),
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                Text(
                    text = stringResource(R.string.github),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        }
    }
}

private fun Color.forDarkAboutGradient(
    surface: Color,
    surfaceLuminance: Float,
    maxLuminance: Float,
): Color {
    val stopLuminance = luminance()
    if (stopLuminance <= maxLuminance) return this

    // Some dark palettes have bright container tones. Keep the animated stops dark enough
    // for the version and author text to remain legible throughout the sweep.
    val opacity = ((maxLuminance - surfaceLuminance) / (stopLuminance - surfaceLuminance))
        .coerceIn(0f..1f)
    return convert(ColorSpaces.LinearSrgb)
        .copy(alpha = opacity)
        .compositeOver(surface.convert(ColorSpaces.LinearSrgb))
        .convert(colorSpace)
}

internal fun UriHandler.openUriOrShowToast(uri: String, context: Context) {
    try {
        openUri(uri = uri)
    } catch (e: Exception) {
        Toast.makeText(
            context,
            context.getString(R.string.error_opening_link),
            Toast.LENGTH_SHORT,
        ).show()
    }
}
