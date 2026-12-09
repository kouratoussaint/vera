package com.fasosoft.vera

import android.app.Application
import com.fasosoft.vera.service.VeraState

class VeraApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        VeraState.init(this)
    }
}
