package dev.anilbeesetti.nextplayer.onboarding

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import dev.anilbeesetti.nextplayer.core.common.storagePermission
import dev.anilbeesetti.nextplayer.core.model.ApplicationPreferences
import dev.anilbeesetti.nextplayer.core.model.BottomBarStyle
import dev.anilbeesetti.nextplayer.core.model.MediaLayoutMode
import dev.anilbeesetti.nextplayer.core.model.ThemeConfig
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ConnectedSingleChoiceButtonGroup
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@OptIn(ExperimentalPermissionsApi::class)
@Composable
internal fun OnboardingScreen(
    preferences: ApplicationPreferences,
    onPreferencesChange: ((ApplicationPreferences) -> ApplicationPreferences) -> Unit,
    onFinish: () -> Unit,
) {
    val context = LocalContext.current
    var requested by rememberSaveable { mutableStateOf(false) }
    val permission = rememberPermissionState(storagePermission) { requested = true }
    val openSettings = requested && !permission.status.isGranted &&
        !permission.status.shouldShowRationale

    OnboardingContent(
        preferences = preferences,
        hasVideoAccess = permission.status.isGranted,
        needsPermissionSettings = openSettings,
        onRequestVideoAccess = {
            if (openSettings) {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = "package:${context.packageName}".toUri()
                    },
                )
            } else {
                permission.launchPermissionRequest()
            }
        },
        onPreferencesChange = onPreferencesChange,
        onFinish = onFinish,
    )
}

private enum class OnboardingPage(val title: Int, val description: Int) {
    WELCOME(
        R.string.onboarding_welcome,
        R.string.onboarding_welcome_description,
    ),
    MEDIA(
        R.string.onboarding_media_title,
        R.string.onboarding_media_description,
    ),
    PERSONALIZE(
        R.string.onboarding_personalize,
        R.string.onboarding_personalize_description,
    ),
}

@Composable
internal fun OnboardingContent(
    preferences: ApplicationPreferences,
    hasVideoAccess: Boolean,
    needsPermissionSettings: Boolean,
    onRequestVideoAccess: () -> Unit,
    onPreferencesChange: ((ApplicationPreferences) -> ApplicationPreferences) -> Unit,
    onFinish: () -> Unit,
) {
    var page by rememberSaveable { mutableStateOf(OnboardingPage.WELCOME) }
    val pages = OnboardingPage.entries
    val goBack = { page = pages[page.ordinal - 1] }
    val progress = stringResource(
        R.string.onboarding_progress,
        page.ordinal + 1,
        pages.size,
    )

    BackHandler(
        enabled = page != OnboardingPage.WELCOME,
        onBack = goBack,
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedContent(
            targetState = page,
            modifier = Modifier.weight(1f).widthIn(max = 480.dp).fillMaxWidth(),
            transitionSpec = {
                val direction = if (targetState.ordinal > initialState.ordinal) {
                    AnimatedContentTransitionScope.SlideDirection.Start
                } else {
                    AnimatedContentTransitionScope.SlideDirection.End
                }
                (slideIntoContainer(direction) { it / 4 } + fadeIn())
                    .togetherWith(slideOutOfContainer(direction) { it / 4 } + fadeOut())
            },
            label = "Onboarding page",
        ) { currentPage ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = 24.dp,
                        vertical = 24.dp,
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (currentPage == OnboardingPage.PERSONALIZE) {
                    Arrangement.Top
                } else {
                    Arrangement.Center
                },
            ) {
                OnboardingHeading(currentPage)
                when (currentPage) {
                    OnboardingPage.WELCOME -> {
                        Spacer(Modifier.height(24.dp))
                        WelcomeArtwork()
                        OnboardingDescription(
                            currentPage.description,
                            Modifier.padding(top = 20.dp),
                        )
                    }

                    OnboardingPage.MEDIA -> {
                        Spacer(Modifier.height(28.dp))
                        VideoLibraryArtwork()
                        if (hasVideoAccess) {
                            Text(
                                text = stringResource(R.string.onboarding_media_granted),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 20.dp),
                            )
                        }
                    }

                    OnboardingPage.PERSONALIZE -> AppearanceChoices(
                        preferences = preferences,
                        onPreferencesChange = onPreferencesChange,
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(
                topStart = 32.dp,
                topEnd = 32.dp,
            ),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                    .wrapContentWidth()
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .padding(
                        horizontal = 24.dp,
                        vertical = 12.dp,
                    ),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (page != OnboardingPage.WELCOME) {
                        FilledTonalIconButton(onClick = goBack) {
                            Icon(
                                imageVector = NextIcons.ArrowBack,
                                contentDescription = stringResource(R.string.navigate_up),
                            )
                        }
                    }
                    Text(
                        text = progress,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier.weight(1.5f),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Button(
                            shapes = ButtonDefaults.shapes(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                            onClick = {
                                when (page) {
                                    OnboardingPage.WELCOME -> page = OnboardingPage.MEDIA

                                    OnboardingPage.MEDIA -> if (hasVideoAccess) {
                                        page = OnboardingPage.PERSONALIZE
                                    } else {
                                        onRequestVideoAccess()
                                    }

                                    OnboardingPage.PERSONALIZE -> onFinish()
                                }
                            },
                        ) {
                            Text(
                                text = stringResource(
                                    when {
                                        page == OnboardingPage.PERSONALIZE ->
                                            R.string.onboarding_finish

                                        page == OnboardingPage.MEDIA && needsPermissionSettings ->
                                            R.string.open_settings

                                        page == OnboardingPage.MEDIA && !hasVideoAccess ->
                                            R.string.onboarding_allow_media

                                        else -> R.string.onboarding_continue
                                    },
                                ),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                if (page == OnboardingPage.MEDIA && !hasVideoAccess) {
                    TextButton(
                        onClick = { page = OnboardingPage.PERSONALIZE },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(text = stringResource(R.string.onboarding_skip))
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingHeading(page: OnboardingPage) {
    val welcome = page == OnboardingPage.WELCOME
    Text(
        text = stringResource(page.title),
        style = if (welcome) {
            MaterialTheme.typography.headlineSmall
        } else {
            MaterialTheme.typography.headlineLarge
        },
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
    if (welcome) {
        Text(
            text = stringResource(R.string.onboarding_app_name),
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
    }
    if (!welcome) {
        OnboardingDescription(
            page.description,
            Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun OnboardingDescription(description: Int, modifier: Modifier) {
    Text(
        text = stringResource(description),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

@Composable
private fun VideoLibraryArtwork() {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.widthIn(max = 280.dp).fillMaxWidth().height(164.dp),
        contentAlignment = Alignment.Center,
    ) {
        VideoLibraryTile(
            icon = NextIcons.Folder,
            modifier = Modifier.align(Alignment.TopStart).rotate(-12f),
            colors.tertiaryContainer,
            colors.onTertiaryContainer,
        )
        VideoLibraryTile(
            icon = NextIcons.Playlist,
            modifier = Modifier.align(Alignment.BottomEnd).rotate(12f),
            colors.secondaryContainer,
            colors.onSecondaryContainer,
        )
        VideoLibraryTile(
            icon = NextIcons.Video,
            modifier = Modifier,
            colors.primaryContainer,
            colors.onPrimaryContainer,
        )
    }
}

@Composable
private fun VideoLibraryTile(
    icon: ImageVector,
    modifier: Modifier,
    containerColor: Color,
    contentColor: Color,
) {
    Box(
        modifier = modifier
            .size(
                width = 112.dp,
                height = 92.dp,
            )
            .background(
                containerColor,
                MaterialTheme.shapes.extraLarge,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(40.dp),
        )
    }
}

@Composable
private fun AppearanceChoices(
    preferences: ApplicationPreferences,
    onPreferencesChange: ((ApplicationPreferences) -> ApplicationPreferences) -> Unit,
) {
    Column(
        modifier = Modifier.padding(top = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column {
            OnboardingChoiceLabel(R.string.onboarding_theme)
            Column(
                modifier = Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ThemeConfig.entries.forEach { theme ->
                    val selected = theme == preferences.themeConfig
                    val (icon, label) = when (theme) {
                        ThemeConfig.SYSTEM -> NextIcons.Style to R.string.system
                        ThemeConfig.OFF -> NextIcons.Brightness to R.string.onboarding_theme_light
                        ThemeConfig.ON -> NextIcons.DarkMode to R.string.onboarding_theme_dark
                    }
                    Surface(
                        selected = selected,
                        onClick = { onPreferencesChange { it.copy(themeConfig = theme) } },
                        shape = MaterialTheme.shapes.large,
                        color = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(label),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            RadioButton(
                                selected = selected,
                                onClick = null,
                            )
                        }
                    }
                }
            }
        }
        Column {
            OnboardingChoiceLabel(R.string.media_layout)
            ConnectedSingleChoiceButtonGroup(
                options = MediaLayoutMode.entries,
                selectedOption = preferences.mediaLayoutMode,
                onSelect = { mode -> onPreferencesChange { it.copy(mediaLayoutMode = mode) } },
                label = {
                    stringResource(
                        if (it == MediaLayoutMode.LIST) R.string.list else R.string.grid,
                    )
                },
            )
        }
        Column {
            OnboardingChoiceLabel(R.string.bottom_bar_title)
            ConnectedSingleChoiceButtonGroup(
                options = BottomBarStyle.entries,
                selectedOption = preferences.bottomBarStyle,
                onSelect = { style -> onPreferencesChange { it.copy(bottomBarStyle = style) } },
                label = {
                    stringResource(
                        if (it == BottomBarStyle.FLOATING) {
                            R.string.bottom_bar_floating
                        } else {
                            R.string.bottom_bar_material
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun OnboardingChoiceLabel(label: Int) {
    Text(
        text = stringResource(label),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.semantics { heading() },
    )
}
