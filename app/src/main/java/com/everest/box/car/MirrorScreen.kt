package com.everest.box.car

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import androidx.annotation.DrawableRes
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.everest.box.R
import com.everest.box.core.CarAudioRouter
import com.everest.box.core.MirrorHub
import com.everest.box.core.MirrorStatus
import com.everest.box.core.Prefs
import com.everest.box.input.GestureBridge
import com.everest.box.mirror.MirrorEngine
import com.everest.box.ui.MainActivity
import com.everest.box.voice.VoiceController
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * The car-side screen: a full-bleed drawing surface showing the phone, with a slim
 * action strip (Back / Home / Recents / Rotate) and a Pan button for scrolling.
 */
class MirrorScreen(carContext: CarContext) : Screen(carContext), DefaultLifecycleObserver {

    private val bridge = GestureBridge {
        toast("Bật \"Điều khiển cảm ứng\" trong app Everest Box trên điện thoại")
    }

    private val surfaceCallback = object : SurfaceCallback {
        override fun onSurfaceAvailable(container: SurfaceContainer) {
            val surface = container.surface ?: return
            MirrorEngine.attachOutput(surface, container.width, container.height, container.dpi)
            CarAudioRouter.ensureCarAudioRouting(carContext)
        }

        override fun onVisibleAreaChanged(visibleArea: Rect) {
            MirrorEngine.setVisibleArea(visibleArea)
        }

        override fun onStableAreaChanged(stableArea: Rect) = Unit

        override fun onSurfaceDestroyed(container: SurfaceContainer) {
            MirrorEngine.detachOutput()
        }

        override fun onClick(x: Float, y: Float) {
            if (MirrorHub.status.value !is MirrorStatus.Live) {
                openPhoneApp()
                return
            }
            bridge.click(x, y)
        }
        override fun onScroll(distanceX: Float, distanceY: Float) = bridge.scroll(distanceX, distanceY)
        override fun onFling(velocityX: Float, velocityY: Float) = bridge.fling(velocityX, velocityY)
        override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) = Unit
    }

    init {
        lifecycle.addObserver(this)
    }

    override fun onCreate(owner: LifecycleOwner) {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(surfaceCallback)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(MirrorHub.status, Prefs.forceLandscape.flow) { _, _ -> }.collect { invalidate() }
            }
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(null)
    }

    override fun onGetTemplate(): Template {
        val live = MirrorHub.status.value is MirrorStatus.Live

        val strip = ActionStrip.Builder()
            .addAction(iconAction(R.drawable.ic_car_back) { bridge.global(AccessibilityService.GLOBAL_ACTION_BACK) })
            .addAction(iconAction(R.drawable.ic_car_home) { bridge.global(AccessibilityService.GLOBAL_ACTION_HOME) })
            .addAction(iconAction(R.drawable.ic_car_apps) { openCarApps() })
            .addAction(
                if (live) iconAction(R.drawable.ic_car_rotate) { toggleRotation() }
                else iconAction(R.drawable.ic_car_play) { openPhoneApp() },
            )
            .build()

        val builder = NavigationTemplate.Builder().setActionStrip(strip)
        if (carContext.carAppApiLevel >= 2) {
            // PAN enables "drag" mode on the surface; Mic triggers native Vietnamese voice commands; Recents switches apps.
            val mapStrip = ActionStrip.Builder()
                .addAction(Action.PAN)
                .addAction(iconAction(R.drawable.ic_car_mic) { triggerVoiceCommand() })
                .addAction(iconAction(R.drawable.ic_car_recents) { bridge.global(AccessibilityService.GLOBAL_ACTION_RECENTS) })
                .build()
            builder
                .setMapActionStrip(mapStrip)
                .setPanModeListener { inPan ->
                    if (inPan) toast("Chế độ vuốt: kéo trên màn hình xe để cuộn")
                }
        }
        return builder.build()
    }

    private fun openCarApps() {
        screenManager.push(CarAppsScreen(carContext))
    }

    private fun triggerVoiceCommand() {
        toast("Đang nghe… Nói tên app và từ khóa cần tìm")
        VoiceController.startListening(carContext) { feedback ->
            toast(feedback)
        }
    }

    private fun toggleRotation() {
        val next = !Prefs.forceLandscape.value
        Prefs.forceLandscape.set(next)
        toast(if (next) "Đã xoay ngang điện thoại" else "Đã trả về xoay tự động")
    }

    private fun openPhoneApp() {
        val intent = Intent(carContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(MainActivity.EXTRA_AUTOSTART, true)
        runCatching { carContext.applicationContext.startActivity(intent) }
        toast("Xác nhận \"Bắt đầu\" trên điện thoại để chiếu màn hình")
    }

    private fun iconAction(@DrawableRes icon: Int, onClick: () -> Unit): Action =
        Action.Builder()
            .setIcon(CarIcon.Builder(IconCompat.createWithResource(carContext, icon)).build())
            .setOnClickListener(onClick)
            .build()

    private fun toast(text: String) {
        CarToast.makeText(carContext, text, CarToast.LENGTH_LONG).show()
    }
}
