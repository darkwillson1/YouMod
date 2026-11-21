package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.network.NetworkMonitor
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.StreamixRepository
import com.example.media.MediaEngine

class AppContainer(application: Application) {
    val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
    val mediaEngine: MediaEngine by lazy { MediaEngine(application) }
    val preferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(application)
    }
    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(application) }
    val repository: StreamixRepository by lazy {
        StreamixRepository(
            videoDao = database.videoDao(),
            mediaEngine = mediaEngine,
            preferencesRepository = preferencesRepository,
            networkMonitor = networkMonitor
        )
    }
}

class StreamixApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
