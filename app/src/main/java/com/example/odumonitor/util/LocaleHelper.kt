package com.example.odumonitor.util

import android.content.Context
import android.content.res.Configuration
import com.example.odumonitor.data.local.AppLanguage
import com.example.odumonitor.data.local.WidgetPreferences
import java.util.Locale

/**
 * Applies the user's chosen in-app language without instantiating SecureCredentialStore
 * during Activity.attachBaseContext.
 */
object LocaleHelper {

    fun readSavedLanguage(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences(
            WidgetPreferences.PREF_NAME_PUBLIC,
            Context.MODE_PRIVATE
        )
        return AppLanguage.fromName(
            prefs.getString(WidgetPreferences.KEY_APP_LANGUAGE, AppLanguage.SYSTEM.name)
        )
    }

    fun wrap(context: Context, language: AppLanguage = readSavedLanguage(context)): Context {
        if (language == AppLanguage.SYSTEM || language.tag.isBlank()) {
            return context
        }
        val locale = Locale(language.tag)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
}
