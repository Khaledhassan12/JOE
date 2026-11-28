package com.khaledhassan.joseph.language

import android.content.Context
import androidx.core.content.edit
import android.content.res.Configuration
import java.util.Locale

/**
 * The language the app's own words are in.
 *
 * [SYSTEM] follows the phone: Arabic on an Arabic phone, English on every
 * other. That needs no code - Android picks values-ar for an Arabic phone and
 * the plain values for everything else - so it is the one choice that leaves
 * the context alone. [ENGLISH] and [ARABIC] are the user's own, whatever the
 * phone says.
 */
enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    ARABIC("ar"),
}

/**
 * Where the choice is kept, and how it reaches the words.
 *
 * Kept in the app's preferences file (Prefs) under one key. A new language
 * only takes hold in a window made after it, so Settings recreates its
 * activity when the choice changes (see [recreateAfterChange]).
 */
object Language {
    private const val KEY = "language"

    fun choice(context: Context): AppLanguage {
        val saved = context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE).getString(KEY, null)
        return AppLanguage.entries.firstOrNull { it.name == saved } ?: AppLanguage.SYSTEM
    }

    fun set(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)
            .edit { putString(KEY, language.name) }
        Strings.init(context)
    }

    /**
     * [base] speaking the chosen language. Called from every
     * attachBaseContext of an activity or service that shows words, so each
     * one - the notification a service posts included - reads its strings in
     * the same language as the screen.
     */
    fun wrap(base: Context): Context {
        val tag = choice(base).tag ?: return base
        val locale = Locale.forLanguageTag(tag)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }

    /** Whether the words now run right to left. */
    fun isArabic(context: Context): Boolean = context.resources.configuration.locales[0].language == "ar"

    /**
     * The locale for the names of months and days: the chosen language's,
     * with Latin digits in both. The looks' fonts have no Arabic-Indic
     * digits, so the numbers stay as they were; only the words change.
     */
    fun nameLocale(context: Context): Locale {
        val language = context.resources.configuration.locales[0].language
        return Locale.Builder()
            .setLanguage(if (language == "ar") "ar" else "en")
            .setRegion(if (language == "ar") "EG" else "US")
            .setUnicodeLocaleKeyword("nu", "latn")
            .build()
    }
}

/** Where Prefs keeps its file; repeated here because Prefs is internal to the app module's root package. */
private const val PREFS_FILE = "jemrec"
