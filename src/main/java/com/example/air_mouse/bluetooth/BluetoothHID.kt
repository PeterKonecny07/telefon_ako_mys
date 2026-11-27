package com.example.airmouse.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.util.Log
import java.util.concurrent.Executor

@SuppressLint("MissingPermission")
class BluetoothHidMouseManager(
    private val context: Context,
    private val executor: Executor,
    private val onStatusChanged: (statusText: String, isConnected: Boolean) -> Unit
) {
    companion object {
        private const val TAG = "BtHidMouse"

        val MOUSE_DESCRIPTOR: ByteArray = byteArrayOf(
            0x05, 0x01,       // Usage Page (Generic Desktop)
            0x09, 0x02,       // Usage (Mouse)
            0xA1.toByte(), 0x01, // Collection (Application)
            0x09, 0x01,       //   Usage (Pointer)
            0xA1.toByte(), 0x00, //   Collection (Physical)
            0x05, 0x09,       //     Usage Page (Buttons)
            0x19, 0x01,       //     Usage Minimum (1)
            0x29, 0x03,       //     Usage Maximum (3)
            0x15, 0x00,       //     Logical Minimum (0)
            0x25, 0x01,       //     Logical Maximum (1)
            0x95.toByte(), 0x03, //     Report Count (3)
            0x75, 0x01,       //     Report Size (1)
            0x81.toByte(), 0x02, //     Input (Data, Var, Abs)
            0x95.toByte(), 0x01, //     Report Count (1)
            0x75, 0x05,       //     Report Size (5)
            0x81.toByte(), 0x03, //     Input (Const)
            0x05, 0x01,       //     Usage Page (Generic Desktop)
            0x09, 0x30,       //     Usage (X)
            0x09, 0x31,       //     Usage (Y)
            0x09, 0x38,       //     Usage (Wheel)
            0x15, 0x81.toByte(), //     Logical Minimum (-127)
            0x25, 0x7F,       //     Logical Maximum (127)
            0x75, 0x08,       //     Report Size (8)
            0x95.toByte(), 0x03, //     Report Count (3)
            0x81.toByte(), 0x06, //     Input (Data, Var, Rel)
            0xC0.toByte(),    //   End Collection
            0xC0.toByte()     // End Collection
        )
    }

    private var hidDevice: BluetoothHidDevice? = null
    private var hostDevice: BluetoothDevice? = null
    var isAppRegistered: Boolean = false
        private set

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            hidDevice = proxy as BluetoothHidDevice
            onStatusChanged("Služba spustená, registrujem myš...", false)
            registerHidApp()
        }

        override fun onServiceDisconnected(profile: Int) {
            hidDevice = null
            isAppRegistered = false
            onStatusChanged("Služba odpojená", false)
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            isAppRegistered = registered
            Log.d(TAG, "HID App registered: $registered")
            if (registered) {
                onStatusChanged("Pripravené! Pripojte sa z PC.", false)
            } else {
                onStatusChanged("Chyba registrácie HID profilu", false)
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    hostDevice = device
                    onStatusChanged("PRIPOJENÉ k ${device?.name ?: "PC"}", true)
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    hostDevice = null
                    onStatusChanged("Odpojené", false)
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    onStatusChanged("Pripájam sa...", false)
                }
            }
        }
    }

    fun init() {
        val adapter = BluetoothAdapter.getDefaultAdapter() ?: return
        adapter.getProfileProxy(context, serviceListener, BluetoothProfile.HID_DEVICE)
    }

    private fun registerHidApp() {
        val sdp = BluetoothHidDeviceAppSdpSettings(
            "AirMouse",
            "Gyroskopická Myš",
            "AirMouseOrg",
            BluetoothHidDevice.SUBCLASS1_MOUSE,
            MOUSE_DESCRIPTOR
        )
        hidDevice?.registerApp(sdp, null, null, executor, hidCallback)
    }

    fun connectTo(device: BluetoothDevice) {
        if (!isAppRegistered) {
            onStatusChanged("Čaká sa na registráciu HID...", false)
            return
        }
        hidDevice?.connect(device)
    }

    fun sendMouseReport(buttons: Int, dx: Int, dy: Int, wheel: Int = 0) {
        val device = hostDevice ?: return
        val report = byteArrayOf(
            buttons.toByte(),
            dx.coerceIn(-127, 127).toByte(),
            dy.coerceIn(-127, 127).toByte(),
            wheel.coerceIn(-127, 127).toByte()
        )
        hidDevice?.sendReport(device, 0, report)
    }

    fun release() {
        hidDevice?.let { hid ->
            hostDevice?.let { hid.disconnect(it) }
            hid.unregisterApp()
        }
        BluetoothAdapter.getDefaultAdapter()?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hidDevice)
    }
}