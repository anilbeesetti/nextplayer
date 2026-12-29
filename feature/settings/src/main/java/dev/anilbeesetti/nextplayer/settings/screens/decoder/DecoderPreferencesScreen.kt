package dev.anilbeesetti.nextplayer.settings.screens.decoder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.anilbeesetti.nextplayer.core.model.VideoDecoderPreference
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.ClickablePreferenceItem
import dev.anilbeesetti.nextplayer.core.ui.components.NextTopAppBar
import dev.anilbeesetti.nextplayer.core.ui.components.RadioTextButton
import dev.anilbeesetti.nextplayer.core.ui.components.rememberTvListFocusRequester
import dev.anilbeesetti.nextplayer.core.ui.components.tvFocusDown
import dev.anilbeesetti.nextplayer.core.ui.components.tvListFocus
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons
import dev.anilbeesetti.nextplayer.settings.composables.OptionsDialog

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
internal fun DecoderPreferencesScreen(
    viewModel: DecoderPreferencesViewModel,
    onNavigateUp: () -> Unit,
) {
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val listFocusRequester = rememberTvListFocusRequester()
    Scaffold(
        topBar = {
            NextTopAppBar(
                title = stringResource(R.string.decoder),
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onNavigateUp,
                        modifier = Modifier.tvFocusDown(target = listFocusRequester),
                    ) {
                        Icon(
                            imageVector = NextIcons.ArrowBack,
                            contentDescription = stringResource(R.string.navigate_up),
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
                .verticalScroll(rememberScrollState())
                .tvListFocus(focusRequester = listFocusRequester)
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            DecoderPreferenceItem(
                title = stringResource(R.string.decoder_local),
                description = stringResource(R.string.decoder_local_description),
                selected = preferences.localVideoDecoder,
                onSelect = viewModel::setLocalDecoder,
                isFirstItem = true,
            )
            DecoderPreferenceItem(
                title = stringResource(R.string.decoder_network),
                description = stringResource(R.string.decoder_network_description),
                selected = preferences.networkVideoDecoder,
                onSelect = viewModel::setNetworkDecoder,
                isLastItem = true,
            )
        }
    }
}

@Composable
private fun DecoderPreferenceItem(
    title: String,
    description: String,
    selected: VideoDecoderPreference,
    onSelect: (VideoDecoderPreference) -> Unit,
    isFirstItem: Boolean = false,
    isLastItem: Boolean = false,
) {
    var showOptions by rememberSaveable { mutableStateOf(false) }
    ClickablePreferenceItem(
        title = title,
        description = description,
        icon = NextIcons.Decoder,
        onClick = { showOptions = true },
        isFirstItem = isFirstItem,
        isLastItem = isLastItem,
    )
    if (showOptions) {
        OptionsDialog(
            text = title,
            onDismissClick = { showOptions = false },
        ) {
            items(VideoDecoderPreference.entries) { decoder ->
                RadioTextButton(
                    text = stringResource(decoder.labelRes),
                    selected = decoder == selected,
                    onClick = {
                        onSelect(decoder)
                        showOptions = false
                    },
                )
            }
        }
    }
}

private val VideoDecoderPreference.labelRes: Int
    get() = when (this) {
        VideoDecoderPreference.HARDWARE -> R.string.decoder_mode_hardware
        VideoDecoderPreference.HW_PLUS -> R.string.decoder_mode_hardware_plus
        VideoDecoderPreference.SOFTWARE -> R.string.decoder_mode_app_software
    }
