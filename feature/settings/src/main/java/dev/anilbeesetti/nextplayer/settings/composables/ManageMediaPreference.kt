package dev.anilbeesetti.nextplayer.settings.composables

import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.anilbeesetti.nextplayer.core.common.extensions.openManageMediaSettings
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.components.PreferenceSwitch
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

/**
 * Shows whether the app may manage media, which lets it delete without the system asking again.
 * Only the system settings can change that, so a click opens them.
 */
@RequiresApi(Build.VERSION_CODES.S)
@Composable
internal fun ManageMediaPreference(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var canManageMedia by remember { mutableStateOf(value = MediaStore.canManageMedia(context)) }

    // The permission changes while the system settings are in front.
    LifecycleResumeEffect(Unit) {
        canManageMedia = MediaStore.canManageMedia(context)
        onPauseOrDispose {}
    }

    PreferenceSwitch(
        modifier = modifier,
        title = stringResource(id = R.string.manage_media),
        description = stringResource(id = R.string.manage_media_description),
        icon = NextIcons.Delete,
        isChecked = canManageMedia,
        onClick = context::openManageMediaSettings,
    )
}
