package com.openbrush.picoviewer.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.openbrush.picoviewer.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
