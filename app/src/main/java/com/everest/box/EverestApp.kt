package com.everest.box

import android.app.Application
import com.everest.box.core.CallManager
import com.everest.box.core.CarAudioRouter
import com.everest.box.core.Prefs
import com.everest.box.mirror.MirrorEngine

class EverestApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        MirrorEngine.init(this)
        CallManager.init(this)
        CarAudioRouter.init(this)
    }
}
