package dev.anilbeesetti.nextplayer.navigation

import android.app.Activity
import android.os.Build
import android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
import android.view.WindowManager.LayoutParams.MATCH_PARENT

internal class ColorOsPredictiveBack(private val activity: Activity) {
    private var addedNoLimits = false
    private var widened = false

    fun update() {
        if (!needsColorOsPredictiveBackWorkaround()) return

        val window = activity.window
        if (activity.isInMultiWindowMode) {
            if (widened) {
                if (addedNoLimits) window.clearFlags(FLAG_LAYOUT_NO_LIMITS)
                window.setLayout(
                    MATCH_PARENT,
                    window.attributes.height,
                )
                widened = false
            }
            return
        }
        if (widened || window.attributes.width != MATCH_PARENT) return

        val displayBounds = activity.windowManager.maximumWindowMetrics.bounds
        if (activity.windowManager.currentWindowMetrics.bounds != displayBounds) return

        // ColorOS 17 withholds the edge touches an equal-size window needs to calculate progress.
        // A one-pixel overhang makes Android dispatch progress from the system instead.
        addedNoLimits = window.attributes.flags and FLAG_LAYOUT_NO_LIMITS == 0
        window.addFlags(FLAG_LAYOUT_NO_LIMITS)
        window.setLayout(
            displayBounds.width() + 1,
            window.attributes.height,
        )
        widened = true
    }
}

internal fun needsColorOsPredictiveBackWorkaround(
    sdk: Int = Build.VERSION.SDK_INT,
    manufacturer: String = Build.MANUFACTURER,
): Boolean = sdk == Build.VERSION_CODES.CINNAMON_BUN &&
    manufacturer.equals(
        "OPPO",
        ignoreCase = true,
    )
