package com.kosic.app.backend.data

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import com.kosic.app.backend.model.AppLanguage
import java.util.Locale

/**
 * Lightweight, dependency-free in-app locale manager supporting Android 9–17.
 * Persists the user's choice synchronously in SharedPreferences for cold-start
 * `attachBaseContext`, and syncs Android 13+ `LocaleManager.applicationLocales`.
 */
object LocaleManagerHelper {

    private const val PREFS_NAME = "kosic_locale_prefs"
    private const val KEY_LANG_TAG = "app_language_tag"

    fun readSavedTag(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANG_TAG, "")
            .orEmpty()

    fun saveTag(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG_TAG, language.tag)
            .apply()
    }

    fun wrapContext(base: Context): Context {
        val tag = readSavedTag(base)
        return wrapWithTag(base, tag)
    }

    fun wrapWithLanguage(base: Context, language: AppLanguage): Context =
        wrapWithTag(base, language.tag)

    private fun wrapWithTag(base: Context, tag: String): Context {
        if (tag.isBlank()) {
            val sysLocale = Resources.getSystem().configuration.locales.get(0)
            if (sysLocale != null) Locale.setDefault(sysLocale)
            return base
        }
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        return base.createConfigurationContext(config)
    }

    /**
     * Persists the new language and applies it cleanly across Android 9–17
     * without interrupting background audio playback in PlaybackService.
     */
    fun applyLanguage(activity: Activity?, context: Context, language: AppLanguage) {
        saveTag(context, language)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val lm = context.getSystemService(LocaleManager::class.java)
            if (lm != null) {
                val list = if (language.tag.isBlank()) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(language.tag)
                }
                lm.applicationLocales = list
            }
        }
        activity?.recreate()
    }
}
