package com.everest.box.car

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import com.everest.box.core.MirrorHub
import com.everest.box.core.Permissions

enum class CarLinkKind { ANDROID_AUTO, BLUETOOTH, USB, STANDBY }

data class CarLinkState(
    val kind: CarLinkKind,
    val label: String,
)

/**
 * Inspects real live car connection channels: Android Auto, Car Bluetooth Audio/Handsfree,
 * and USB data/accessory cable so the dashboard accurately reflects wired & wireless status.
 */
object CarConnectionMonitor {

    @SuppressLint("MissingPermission")
    fun current(context: Context): CarLinkState {
        if (MirrorHub.carDisplay.value) {
            return CarLinkState(CarLinkKind.ANDROID_AUTO, "Android Auto")
        }

        // Check active Bluetooth A2DP / SCO audio output devices (works without extra permissions via AudioManager!)
        val am = context.getSystemService(AudioManager::class.java)
        val btAudioDevice = runCatching {
            am?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.firstOrNull { d ->
                d.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    d.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    d.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            }
        }.getOrNull()
        if (btAudioDevice != null) {
            val name = runCatching { btAudioDevice.productName?.toString()?.trim() }.getOrNull()
                .orEmpty().take(16)
            return CarLinkState(
                CarLinkKind.BLUETOOTH,
                if (name.isNotEmpty() && !name.equals("Bluetooth", ignoreCase = true)) name else "Bluetooth",
            )
        }

        // Fallback Bluetooth profile connection check when BLUETOOTH_CONNECT is granted
        if (Permissions.hasBluetoothPermission(context)) {
            val adapter: BluetoothAdapter? = runCatching {
                context.getSystemService(BluetoothManager::class.java)?.adapter
            }.getOrNull()
            val connected = runCatching {
                adapter != null && adapter.isEnabled && (
                    adapter.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothProfile.STATE_CONNECTED ||
                        adapter.getProfileConnectionState(BluetoothProfile.HEADSET) == BluetoothProfile.STATE_CONNECTED
                    )
            }.getOrDefault(false)
            if (connected) {
                return CarLinkState(CarLinkKind.BLUETOOTH, "Bluetooth Xe")
            }
        }

        // Check USB accessory or USB cable plugged in
        val hasUsbAccessory = runCatching {
            context.getSystemService(UsbManager::class.java)?.accessoryList?.isNotEmpty() == true
        }.getOrDefault(false)
        val battery = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val pluggedUsb = battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) == BatteryManager.BATTERY_PLUGGED_USB
        if (hasUsbAccessory || pluggedUsb) {
            return CarLinkState(CarLinkKind.USB, "Cáp USB")
        }

        return CarLinkState(CarLinkKind.STANDBY, "Sẵn sàng")
    }
}
