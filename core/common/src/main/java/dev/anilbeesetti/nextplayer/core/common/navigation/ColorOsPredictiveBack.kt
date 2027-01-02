package dev.anilbeesetti.nextplayer.core.common.navigation

import android.app.Activity
import android.os.Build
import android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
import android.view.WindowManager.LayoutParams.MATCH_PARENT

class ColorOsPredictiveBack(private val activity: Activity) {
    private var hasInAppBackDestination = false
    private var addedNoLimits = false
    private var originalVerticalMargin: Float? = null

    fun setInAppBackDestination(available: Boolean) {
        hasInAppBackDestination = available
        update()
    }

    fun update() {
        if (!needsColorOsPredictiveBackWorkaround()) return

        val window = activity.window
        // Leave the window unmodified when Android owns the transition out of the app.
        if (!hasInAppBackDestination || activity.isInMultiWindowMode) {
            originalVerticalMargin?.let { margin ->
                window.attributes = window.attributes.apply { verticalMargin = margin }
                if (addedNoLimits) window.clearFlags(FLAG_LAYOUT_NO_LIMITS)
                originalVerticalMargin = null
            }
            return
        }
        val attributes = window.attributes
        if (originalVerticalMargin != null ||
            attributes.width != MATCH_PARENT ||
            attributes.height != MATCH_PARENT ||
            attributes.x != 0 || attributes.y != 0
        ) {
            return
        }

        val displayBounds = activity.windowManager.maximumWindowMetrics.bounds
        if (activity.windowManager.currentWindowMetrics.bounds != displayBounds) return

        // ColorOS needs a frame different from the display to dispatch back gesture progress.
        // Shift it one pixel using the margin, leaving the fullscreen attributes that Android
        // checks when applying the status bar icon appearance.
        originalVerticalMargin = attributes.verticalMargin
        addedNoLimits = attributes.flags and FLAG_LAYOUT_NO_LIMITS == 0
        window.attributes = attributes.apply {
            flags = flags or FLAG_LAYOUT_NO_LIMITS
            verticalMargin -= 1.5f / displayBounds.height()
        }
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
