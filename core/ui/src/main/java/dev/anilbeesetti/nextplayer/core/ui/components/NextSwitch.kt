package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.core.view.HapticFeedbackConstantsCompat
import androidx.core.view.ViewCompat
import dev.anilbeesetti.nextplayer.core.ui.designsystem.NextIcons

@Composable
fun rememberSwitchHapticFeedback(): () -> Unit {
    val view = LocalView.current
    return remember(view) {
        {
            ViewCompat.performHapticFeedback(
                view,
                HapticFeedbackConstantsCompat.GESTURE_START,
            )
        }
    }
}

@Composable
fun NextSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checkedIcon: ImageVector = NextIcons.Check,
) {
    val switchHapticFeedback = rememberSwitchHapticFeedback()
    val thumbContent: (@Composable () -> Unit)? = if (checked) {
        {
            Icon(
                imageVector = checkedIcon,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        }
    } else {
        null
    }

    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange?.let { change ->
            { value ->
                switchHapticFeedback()
                change(value)
            }
        },
        modifier = modifier,
        enabled = enabled,
        thumbContent = thumbContent,
    )
}
