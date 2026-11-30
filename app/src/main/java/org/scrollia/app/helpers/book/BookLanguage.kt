package org.scrollia.app.helpers.book

import androidx.annotation.Keep
import java.util.Locale

@Keep
sealed class BookLanguage(val name: String, val isoCode: String) {

    companion object {
        fun getAllLanguages() =
            BookLanguage::class.sealedSubclasses.mapNotNull { it.objectInstance }

        /** Resolve an ISO 639 code to a known language, or [AllBooks] if unknown/blank. */
        fun fromIso(code: String?): BookLanguage {
            if (code.isNullOrBlank() || code.equals(AllBooks.isoCode, ignoreCase = true)) {
                return AllBooks
            }
            return getAllLanguages().find { it.isoCode.equals(code, ignoreCase = true) }
                ?: AllBooks
        }

        /** Language name in that language (endonym), e.g. "Español" / "English". */
        fun endonym(code: String): String = when (code.lowercase()) {
            "es" -> "Español"
            "en" -> "English"
            "zh" -> "中文"
            else -> Locale.forLanguageTag(code)
                .getDisplayLanguage(Locale.forLanguageTag(code))
                .replaceFirstChar { it.uppercase() }
                .ifBlank { code }
        }
    }

    @Keep
    data object AllBooks : BookLanguage("All Books", "all")

    @Keep
    data object Chinese : BookLanguage("Chinese", "zh")

    @Keep
    data object Danish : BookLanguage("Danish", "da")

    @Keep
    data object Dutch : BookLanguage("Dutch", "nl")

    @Keep
    data object English : BookLanguage("English", "en")

    @Keep
    data object Esperanto : BookLanguage("Esperanto", "eo")

    @Keep
    data object Finnish : BookLanguage("Finnish", "fi")

    @Keep
    data object French : BookLanguage("French", "fr")

    @Keep
    data object German : BookLanguage("German", "de")

    @Keep
    data object Greek : BookLanguage("Greek", "el")

    @Keep
    data object Hungarian : BookLanguage("Hungarian", "hu")

    @Keep
    data object Italian : BookLanguage("Italian", "it")

    @Keep
    data object Latin : BookLanguage("Latin", "la")

    @Keep
    data object Polish : BookLanguage("Polish", "pl")

    @Keep
    data object Portuguese : BookLanguage("Portuguese", "pt")

    @Keep
    data object Russian : BookLanguage("Russian", "ru")

    @Keep
    data object Spanish : BookLanguage("Spanish", "es")

    @Keep
    data object Swedish : BookLanguage("Swedish", "sv")

    @Keep
    data object Tagalog : BookLanguage("Tagalog", "tl")
}
