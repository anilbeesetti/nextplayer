package dev.anilbeesetti.nextplayer.settings.utils

import java.util.Locale
import java.util.MissingResourceException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal object LocalesHelper {
    private val cacheLock = Mutex()
    private var cachedLocale: Locale? = null
    private var cachedLanguages: List<Pair<String, String>> = emptyList()

    suspend fun getAvailableLocales(displayLocale: Locale): List<Pair<String, String>> =
        withContext(Dispatchers.Default) {
            cacheLock.withLock {
                if (cachedLocale != displayLocale) {
                    cachedLanguages = Locale.getAvailableLocales().mapNotNull { locale ->
                        val language = try {
                            locale.isO3Language
                        } catch (_: MissingResourceException) {
                            ""
                        }
                        if (language.isEmpty()) {
                            null
                        } else {
                            locale.getDisplayLanguage(displayLocale) to language
                        }
                    }.distinctBy { it.second }.sortedBy { it.first }
                    cachedLocale = displayLocale
                }
                cachedLanguages
            }
        }
}
