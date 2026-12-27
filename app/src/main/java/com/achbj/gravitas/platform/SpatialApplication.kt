package com.achbj.gravitas.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.achbj.gravitas.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
