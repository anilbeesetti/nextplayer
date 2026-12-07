package dev.anilbeesetti.nextplayer.onboarding

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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

private enum class OnboardingPage(val title: Int, val description: Int, val icon: ImageVector) {
    WELCOME(
        R.string.onboarding_welcome,
        R.string.onboarding_welcome_description,
        NextIcons.Player,
    ),
    MEDIA(
        R.string.onboarding_media_title,
        R.string.onboarding_media_description,
        NextIcons.Video,
    ),
    PERSONALIZE(
        R.string.onboarding_personalize,
        R.string.onboarding_personalize_description,
        NextIcons.Settings,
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
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp)
                    .semantics { contentDescription = progress },
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                pages.forEach { step ->
                    Spacer(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .background(
                                color = if (step.ordinal <= page.ordinal) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                },
                                shape = CircleShape,
                            ),
                    )
                }
            }
            Crossfade(
                targetState = page,
                modifier = Modifier.weight(1f),
                animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                label = "Onboarding page",
            ) { currentPage ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            top = 16.dp,
                            bottom = 12.dp,
                        ),
                    verticalArrangement = Arrangement.Center,
                ) {
                    OnboardingHeading(currentPage)
                    when (currentPage) {
                        OnboardingPage.WELCOME -> Unit

                        OnboardingPage.MEDIA -> if (hasVideoAccess) {
                            Text(
                                text = stringResource(R.string.onboarding_media_granted),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 16.dp),
                            )
                        }

                        OnboardingPage.PERSONALIZE -> AppearanceChoices(
                            preferences = preferences,
                            onPreferencesChange = onPreferencesChange,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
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
                if (page == OnboardingPage.MEDIA && !hasVideoAccess) {
                    TextButton(onClick = { page = OnboardingPage.PERSONALIZE }) {
                        Text(text = stringResource(R.string.onboarding_skip))
                    }
                }
                Button(
                    modifier = Modifier.weight(1f),
                    shapes = ButtonDefaults.shapes(),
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
                                page == OnboardingPage.PERSONALIZE -> R.string.onboarding_finish

                                page == OnboardingPage.MEDIA && needsPermissionSettings ->
                                    R.string.open_settings

                                page == OnboardingPage.MEDIA && !hasVideoAccess ->
                                    R.string.onboarding_allow_media

                                else -> R.string.onboarding_continue
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingHeading(page: OnboardingPage) {
    val welcome = page == OnboardingPage.WELCOME
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (welcome) 208.dp else 88.dp)
            .background(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.extraLarge,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = page.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(if (welcome) 112.dp else 48.dp),
        )
    }
    Text(
        text = stringResource(page.title),
        style = if (welcome) {
            MaterialTheme.typography.displaySmall
        } else {
            MaterialTheme.typography.headlineMedium
        },
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(
            top = 20.dp,
            bottom = 8.dp,
        ).semantics { heading() },
    )
    Text(
        text = stringResource(page.description),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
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
            ConnectedSingleChoiceButtonGroup(
                options = ThemeConfig.entries,
                selectedOption = preferences.themeConfig,
                onSelect = { theme -> onPreferencesChange { it.copy(themeConfig = theme) } },
                label = {
                    stringResource(
                        when (it) {
                            ThemeConfig.SYSTEM -> R.string.system
                            ThemeConfig.OFF -> R.string.onboarding_theme_light
                            ThemeConfig.ON -> R.string.onboarding_theme_dark
                        },
                    )
                },
            )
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
