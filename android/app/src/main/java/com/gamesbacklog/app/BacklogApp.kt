package com.gamesbacklog.app

import android.app.Application
import com.gamesbacklog.app.data.AppDatabase
import com.gamesbacklog.app.data.BacklogRepository
import com.gamesbacklog.app.data.SettingsStore

class BacklogApp : Application() {

    lateinit var repository: BacklogRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = BacklogRepository(AppDatabase.create(this).gameDao(), SettingsStore(this))
    }
}
