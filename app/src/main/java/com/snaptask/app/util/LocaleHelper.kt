package com.snaptask.app.util

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.snaptask.app.data.preferences.AppLanguage
import com.snaptask.app.data.preferences.AppSettingsRepository
import java.util.Locale

object LocaleHelper {

    fun applyLanguage(context: Context, language: AppLanguage) {
        val prefs = context.applicationContext
            .getSharedPreferences(AppSettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(AppSettingsRepository.KEY_LANGUAGE_TAG, language.tag).commit()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            localeManager?.applicationLocales = if (language.tag.isBlank()) {
                LocaleList.getEmptyLocaleList()
            } else {
                LocaleList.forLanguageTags(language.tag)
            }
        } else if (language.tag.isNotBlank()) {
            Locale.setDefault(Locale(language.tag))
        }
    }

    fun wrapBaseContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base
        }
        val tag = AppSettingsRepository.readLanguageTag(base)
        if (tag.isBlank()) {
            return base
        }
        val locale = Locale(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply {
            setLocales(LocaleList(locale))
        }
        return base.createConfigurationContext(config)
    }
}
