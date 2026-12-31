package dev.anilbeesetti.nextplayer.core.ui.components

import androidx.annotation.StringRes
import dev.anilbeesetti.nextplayer.core.model.SeekbarStyle
import dev.anilbeesetti.nextplayer.core.ui.R

@get:StringRes
val SeekbarStyle.seekbarStyleLabel: Int
    get() = when (this) {
        SeekbarStyle.WAVY -> R.string.now_playing_seekbar_wavy
        SeekbarStyle.FLAT -> R.string.now_playing_seekbar_flat
        SeekbarStyle.CLASSIC -> R.string.now_playing_seekbar_classic
        SeekbarStyle.THICK -> R.string.seekbar_style_thick
    }
