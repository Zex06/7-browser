package com.zex.sevenbrowser

import android.app.Application
import com.zex.sevenbrowser.data.BrowserDatabase
import com.zex.sevenbrowser.data.SettingsStore

class SevenBrowserApp : Application() {
    lateinit var database: BrowserDatabase
        private set
    lateinit var settingsStore: SettingsStore
        private set

    override fun onCreate() {
        super.onCreate()
        database = BrowserDatabase(this)
        settingsStore = SettingsStore(this)
    }
}
