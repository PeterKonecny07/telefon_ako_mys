package com.example.airmouse.bluetooth

import kotlin.math.abs
import kotlin.math.sign

object CursorReportSender {
    private const val MAX_STEP = 120

    fun send(hid: BluetoothHidMouseManager, dxIn: Int, dyIn: Int, buttons: Int = 0, wheel: Int = 0) {
        var dx = dxIn
        var dy = dyIn

        if (dx == 0 && dy == 0) {
            hid.sendMouseReport(buttons, 0, 0, wheel)
            return
        }

        while (dx != 0 || dy != 0) {
            val stepX = clampStep(dx)
            val stepY = clampStep(dy)
            hid.sendMouseReport(buttons, stepX, stepY, wheel)
            dx -= stepX
            dy -= stepY
        }
    }

    private fun clampStep(v: Int): Int {
        if (v == 0) return 0
        val magnitude = minOf(abs(v), MAX_STEP)
        return magnitude * sign(v.toDouble()).toInt()
    }
}