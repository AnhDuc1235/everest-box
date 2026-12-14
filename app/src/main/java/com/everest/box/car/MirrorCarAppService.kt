package com.everest.box.car

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.car.app.CarAppService
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator
import com.everest.box.core.MirrorHub
import com.everest.box.core.MirrorStatus
import com.everest.box.core.Prefs

/** Android Auto entry point. */
class MirrorCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator =
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        } else {
            // Only genuine Android Auto / Automotive hosts may receive the phone image.
            HostValidator.Builder(applicationContext)
                .addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample)
                .build()
        }

    override fun onCreateSession(): Session = object : Session() {
        override fun onCreateScreen(intent: Intent): Screen {
            if (Prefs.autoOpenOnCarConnect.value) {
                val needsStream = MirrorHub.status.value is MirrorStatus.Idle
                CarConnectionReceiver.launchEverestBox(applicationContext, requestStream = needsStream)
            }
            return MirrorScreen(carContext)
        }
    }
}
