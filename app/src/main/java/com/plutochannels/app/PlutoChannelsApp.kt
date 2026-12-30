package com.plutochannels.app

import android.app.Application
import com.plutochannels.app.data.AppController

class PlutoChannelsApp : Application() {
    lateinit var controller: AppController
        private set

    override fun onCreate() {
        super.onCreate()
        controller = AppController(this)
    }
}
