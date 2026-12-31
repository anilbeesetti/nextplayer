package dev.anilbeesetti.nextplayer.settings.utils

import android.content.Context
import androidx.annotation.MainThread
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import dev.anilbeesetti.nextplayer.core.ui.R
import java.text.Collator
import java.util.Locale
import org.koin.core.annotation.Single
import org.xmlpull.v1.XmlPullParser

data class AppLanguage(val tag: String, val label: String)

@Single
class AppLanguageManager(private val context: Context) {
    val supportedLanguages: List<AppLanguage> by lazy {
        val languages = buildList {
            context.resources.getXml(R.xml.app_locales).use { parser ->
                while (parser.next() != XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType == XmlPullParser.START_TAG && parser.name == "locale") {
                        val tag = parser.getAttributeValue(
                            AndroidNamespace,
                            "name",
                        ) ?: continue
                        add(Locale.forLanguageTag(tag).toAppLanguage())
                    }
                }
            }
        }
        val collator = Collator.getInstance(Locale.ROOT)
        languages.sortedWith(compareBy(collator) { it.label })
    }

    fun selectedLanguage(): AppLanguage? =
        AppCompatDelegate.getApplicationLocales()[0]?.toAppLanguage()

    @MainThread
    fun selectLanguage(language: AppLanguage?) {
        AppCompatDelegate.setApplicationLocales(
            LocaleListCompat.forLanguageTags(language?.tag.orEmpty()),
        )
    }

    private fun Locale.toAppLanguage(): AppLanguage = AppLanguage(
        tag = toLanguageTag(),
        label = getDisplayName(this).replaceFirstChar { it.titlecase(this) },
    )

    private companion object {
        const val AndroidNamespace = "http://schemas.android.com/apk/res/android"
    }
}
