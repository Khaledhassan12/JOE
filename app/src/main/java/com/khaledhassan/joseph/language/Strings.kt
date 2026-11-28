package com.khaledhassan.joseph.language

import android.content.Context
import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/**
 * The app's words, for the code that has no Compose scope or Context at hand:
 * the helpers that build a summary, a notification's text, a report line.
 *
 * It reads from the resources of the language the app is set to
 * ([Language.wrap]), made when the process starts ([init]) and again when
 * Settings changes the language ([Language.set]). A screen reads its words
 * through stringResource instead, which is the same thing in the same
 * language. Arguments are all formatted as text (%1$s), so a number is in
 * Latin digits in every language, as the looks' fonts need.
 */
object Strings {
    @Volatile private var resources: Resources? = null

    /** Takes the language from [context]'s application: call at the start of the process, and after a change. */
    fun init(context: Context) {
        resources = Language.wrap(context.applicationContext).resources
    }

    fun get(@StringRes id: Int, vararg args: Any?): String = resources().getString(id, *args)

    /** The text for [count], in the language's own plural forms; [args] fill the placeholders. */
    fun plural(@PluralsRes id: Int, count: Int, vararg args: Any?): String =
        resources().getQuantityString(id, count, *args)

    private fun resources(): Resources =
        resources ?: error("Strings.init(context) has not been called: it runs in JemRecApp.onCreate")
}
