package dev.anilbeesetti.nextplayer.feature.more.screens.more

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.media.services.MediaOperationsService
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.LocalNavigationBottomPadding
import dev.anilbeesetti.nextplayer.core.ui.components.NextListBackgroundShape
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBarAction
import dev.anilbeesetti.nextplayer.core.ui.components.nextTopLevelAppBarTitleStyle
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusRing
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.core.ui.extensions.copy
import dev.anilbeesetti.nextplayer.feature.more.components.moreListBottomPadding

@Composable
fun MoreScreen(
    onHistoryClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onTrashClick: () -> Unit,
    onVaultClick: () -> Unit,
    onLikedClick: () -> Unit,
    tabs: @Composable () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme

    Scaffold(
        topBar = {
            Column {
                NextTopAppBar(
                    title = stringResource(R.string.more),
                    titleStyle = nextTopLevelAppBarTitleStyle,
                    actions = {
                        NextTopAppBarAction(
                            onClick = onSettingsClick,
                            modifier = Modifier.tvFocusRing(),
                        ) {
                            Icon(
                                imageVector = NextIcons.Settings,
                                contentDescription = stringResource(R.string.settings),
                            )
                        }
                    },
                )
                tabs()
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) { scaffoldPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(scaffoldPadding.copy(bottom = 0.dp))
                .clip(NextListBackgroundShape)
                .background(MaterialTheme.colorScheme.background),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(state = rememberScrollState())
                    .tvListFocus()
                    .padding(horizontal = 12.dp)
                    .padding(
                        top = 17.dp,
                        bottom = scaffoldPadding.moreListBottomPadding(
                            LocalNavigationBottomPadding.current,
                        ),
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OverviewShortcut(
                    label = stringResource(R.string.vault),
                    icon = NextIcons.Lock,
                    containerColor = colors.tertiaryContainer,
                    contentColor = colors.onTertiaryContainer,
                    onClick = onVaultClick,
                )
                if (MediaOperationsService.supportsTrash()) {
                    OverviewShortcut(
                        label = stringResource(R.string.trash),
                        icon = NextIcons.Delete,
                        containerColor = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer,
                        onClick = onTrashClick,
                    )
                }
                OverviewShortcut(
                    label = stringResource(R.string.liked),
                    icon = NextIcons.Favorite,
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    onClick = onLikedClick,
                )
                OverviewShortcut(
                    label = stringResource(R.string.history),
                    icon = NextIcons.History,
                    containerColor = colors.surfaceContainerHigh,
                    contentColor = colors.onSurface,
                    onClick = onHistoryClick,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OverviewShortcut(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val height = ButtonDefaults.MediumContainerHeight
    val shapes = ButtonDefaults.shapesFor(height)
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = height).tvFocusRing(shape = shapes.shape),
        shapes = shapes,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = ButtonDefaults.contentPaddingFor(height),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.iconSizeFor(height)),
        )
        Spacer(modifier = Modifier.size(ButtonDefaults.iconSpacingFor(height)))
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = ButtonDefaults.textStyleFor(height),
        )
        Spacer(modifier = Modifier.size(ButtonDefaults.iconSpacingFor(height)))
        Icon(
            imageVector = NextIcons.ArrowForward,
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.iconSizeFor(height)),
        )
    }
}

@Preview
@Composable
private fun MoreScreenPreview() {
    MoreScreen(
        onHistoryClick = {},
        onSettingsClick = {},
        onTrashClick = {},
        onVaultClick = {},
        onLikedClick = {},
    )
}
