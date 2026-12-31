package com.example.odumonitor.di

import android.content.Context
import com.example.odumonitor.data.local.WidgetPreferences
import com.example.odumonitor.data.remote.OduApiService
import com.example.odumonitor.data.repository.OduRepository

/**
 * Lightweight process-wide dependency container using applicationContext only.
 * Prevents duplicate OduRepository, OduApiService, WidgetPreferences, and
 * SecureCredentialStore instances across UI, Service, Receivers, and Widgets.
 */
class AppContainer private constructor(appContext: Context) {

    val widgetPreferences: WidgetPreferences by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        WidgetPreferences(appContext)
    }

    val apiService: OduApiService by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        OduApiService(appContext)
    }

    val repository: OduRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        OduRepository(
            context = appContext,
            apiService = apiService,
            widgetPreferences = widgetPreferences
        )
    }

    companion object {
        @Volatile
        private var instance: AppContainer? = null

        fun get(context: Context): AppContainer =
            instance ?: synchronized(this) {
                instance ?: AppContainer(context.applicationContext).also { instance = it }
            }
    }
}
