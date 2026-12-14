package com.met.lovelocket

import android.app.Application
import com.met.lovelocket.data.SyncWorker

class LoveApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SyncWorker.schedule(this)
    }
}
