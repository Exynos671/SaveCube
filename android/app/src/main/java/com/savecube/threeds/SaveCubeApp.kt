package com.savecube.threeds

import android.app.Application
import com.savecube.threeds.state.AppStateHolder

class SaveCubeApp : Application() {
    lateinit var stateHolder: AppStateHolder
        private set

    override fun onCreate() {
        super.onCreate()
        stateHolder = AppStateHolder(this)
    }
}
