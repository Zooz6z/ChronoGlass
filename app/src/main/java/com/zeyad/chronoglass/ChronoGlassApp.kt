package com.zeyad.chronoglass

import android.app.Application
import com.zeyad.chronoglass.ble.BleWatchManager
import com.zeyad.chronoglass.data.WatchDatabase

class ChronoGlassApp : Application() {
    lateinit var database: WatchDatabase
        private set
    lateinit var bleManager: BleWatchManager
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        database = WatchDatabase(this)
        bleManager = BleWatchManager(this, database)
    }

    companion object {
        lateinit var instance: ChronoGlassApp
            private set
    }
}
