package com.example.airmouse

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.airmouse.bluetooth.BluetoothHidMouseManager
import com.example.airmouse.bluetooth.CursorReportSender
import com.example.airmouse.sensor.GyroSensorProcessor
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var hidManager: BluetoothHidMouseManager
    private lateinit var gyroProcessor: GyroSensorProcessor

    private lateinit var statusText: TextView
    private lateinit var connectButton: Button
    private lateinit var holdToMoveButton: Button
    private lateinit var btnLeftClick: Button
    private lateinit var btnRightClick: Button
    private lateinit var btnScrollUp: Button
    private lateinit var btnScrollDown: Button
    private lateinit var sensitivitySeek: SeekBar
    private lateinit var deviceSpinner: Spinner

    private var pairedDevices: List<BluetoothDevice> = emptyList()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.all { it }) {
            initBluetoothAndDevices()
        } else {
            statusText.text = "Chýbajú Bluetooth povolenia!"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindViews()

        hidManager = BluetoothHidMouseManager(
            context = this,
            executor = Executors.newSingleThreadExecutor()
        ) { statusTextString, connected ->
            runOnUiThread {
                statusText.text = statusTextString
            }
        }

        gyroProcessor = GyroSensorProcessor(this) { dx, dy ->
            CursorReportSender.send(hidManager, dx, dy)
        }

        if (!gyroProcessor.isAvailable()) {
            statusText.text = "Zariadenie nemá gyroskop!"
            return
        }

        setupControls()
        checkAndRequestPermissions()
    }

    private fun bindViews() {
        statusText = findViewById(R.id.statusText)
        connectButton = findViewById(R.id.connectButton)
        holdToMoveButton = findViewById(R.id.holdToMoveButton)
        btnLeftClick = findViewById(R.id.btnLeftClick)
        btnRightClick = findViewById(R.id.btnRightClick)
        btnScrollUp = findViewById(R.id.btnScrollUp)
        btnScrollDown = findViewById(R.id.btnScrollDown)
        sensitivitySeek = findViewById(R.id.sensitivitySeek)
        deviceSpinner = findViewById(R.id.deviceSpinner)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupControls() {
        // Počúvanie na držanie tlačidla pre pohyb kurzora
        gyroProcessor.isPaused = true // Na začiatku pauznuté
        holdToMoveButton.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    gyroProcessor.resetState()
                    gyroProcessor.isPaused = false
                    holdToMoveButton.text = "POHYB AKTÍVNY"
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    gyroProcessor.isPaused = true
                    holdToMoveButton.text = "DRŽ PRE POHYB KURZORA"
                }
            }
            true
        }

        // Tlačidlá kliku
        btnLeftClick.setOnClickListener { sendClickReport(buttons = 1) }
        btnRightClick.setOnClickListener { sendClickReport(buttons = 2) }

        // Tlačidlá skrolovania
        btnScrollUp.setOnClickListener { CursorReportSender.send(hidManager, 0, 0, wheel = 2) }
        btnScrollDown.setOnClickListener { CursorReportSender.send(hidManager, 0, 0, wheel = -2) }

        // Citlivosť
        sensitivitySeek.max = 3000
        sensitivitySeek.progress = gyroProcessor.sensitivity.toInt()
        sensitivitySeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                gyroProcessor.sensitivity = progress.coerceAtLeast(200).toDouble()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Pripojenie k zariadeniu
        connectButton.setOnClickListener {
            pairedDevices.getOrNull(deviceSpinner.selectedItemPosition)?.let { device ->
                statusText.text = "Pripájanie..."
                hidManager.connectTo(device)
            }
        }
    }

    private fun sendClickReport(buttons: Int) {
        // Poslať stlačenie a hneď uvoľnenie tlačidla
        CursorReportSender.send(hidManager, 0, 0, buttons = buttons)
        holdToMoveButton.postDelayed({
            CursorReportSender.send(hidManager, 0, 0, buttons = 0)
        }, 50)
    }

    private fun checkAndRequestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val permissions = arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
            val missing = permissions.filter {
                ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isNotEmpty()) {
                permissionLauncher.launch(missing.toTypedArray())
            } else {
                initBluetoothAndDevices()
            }
        } else {
            initBluetoothAndDevices()
        }
    }

    @SuppressLint("MissingPermission")
    private fun initBluetoothAndDevices() {
        hidManager.init()
        gyroProcessor.start()

        val adapter = BluetoothAdapter.getDefaultAdapter() ?: return
        pairedDevices = adapter.bondedDevices?.toList() ?: emptyList()
        deviceSpinner.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            pairedDevices.map { it.name ?: it.address }
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        gyroProcessor.stop()
        hidManager.release()
    }
}