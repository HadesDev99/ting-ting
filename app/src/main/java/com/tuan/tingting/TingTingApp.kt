package com.tuan.tingting

import android.app.Application
import com.tuan.tingting.service.MonitorForegroundService

class TingTingApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        MonitorForegroundService.createChannel(this)
    }
}
