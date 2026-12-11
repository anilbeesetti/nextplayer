package dev.anilbeesetti.nextplayer.feature.player.extensions

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.result.contract.ActivityResultContract

/**
 * Variant of [androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments] that
 * also lets the caller seed the picker's starting location via [DocumentsContract.EXTRA_INITIAL_URI].
 */
class OpenMultipleDocumentsAtInitialUri :
    ActivityResultContract<OpenMultipleDocumentsAtInitialUri.Input, List<Uri>>() {

    class Input(val mimeTypes: Array<String>, val initialUri: Uri? = null)

    override fun createIntent(context: Context, input: Input): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
            .putExtra(
                Intent.EXTRA_ALLOW_MULTIPLE,
                true,
            )
            .putExtra(
                Intent.EXTRA_MIME_TYPES,
                input.mimeTypes,
            )
            .apply {
                if (input.initialUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    putExtra(
                        DocumentsContract.EXTRA_INITIAL_URI,
                        input.initialUri,
                    )
                }
            }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val clipData: ClipData? = intent.clipData
        return if (clipData != null) {
            (0 until clipData.itemCount).mapNotNull { index ->
                clipData.getItemAt(index).uri
            }
        } else {
            listOfNotNull(intent.data)
        }
    }
}
