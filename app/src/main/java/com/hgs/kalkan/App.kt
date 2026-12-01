package com.hgs.kalkan

import android.app.Application
import com.hgs.kalkan.data.Graph
import com.hgs.kalkan.logic.Notifier
import com.hgs.kalkan.logic.PassageManager
import kotlinx.coroutines.launch

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Graph.init(this)
        Notifier.createChannels(this)
        Graph.appScope.launch { PassageManager.scheduleExistingPending(this@App) }
    }
}
