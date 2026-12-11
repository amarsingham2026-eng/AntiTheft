package com.example.antitheft

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import java.io.File
import kotlin.math.abs

class GuardService : LifecycleService(), SensorEventListener {

    private var player: MediaPlayer? = null
    private var alarmOn = false
    private lateinit var am: AudioManager
    private val handler = Handler(Looper.getMainLooper())

    // Volume kam hote hi wapas max
    private val volObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            if (alarmOn) am.setStreamVolume(
                AudioManager.STREAM_ALARM,
                am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
        }
    }

    // Owner ne sahi unlock kiya -> alarm band
    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { stopAlarm() }
    }

    override fun onCreate() {
        super.onCreate()
        am = getSystemService(AUDIO_SERVICE) as AudioManager
        val ch = "guard"
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(ch, "Guard", NotificationManager.IMPORTANCE_LOW))
        val n = NotificationCompat.Builder(this, ch)
            .setContentTitle("Anti-theft active")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock).build()

        val camOk = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        if (camOk) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        startForeground(1, n, type)

        contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, volObserver)
        ContextCompat.registerReceiver(this, unlockReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_EXPORTED)
        val sm = getSystemService(SENSOR_SERVICE) as SensorManager
        sm.registerListener(this, sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
            SensorManager.SENSOR_DELAY_NORMAL)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == "ALARM") triggerAlarm()
        return START_STICKY
    }

    // Motion trigger (sirf jab armed ho)
    private var last = floatArrayOf(0f, 0f, 0f)
    override fun onSensorChanged(e: SensorEvent) {
        val armed = getSharedPreferences("p", 0).getBoolean("armed", false)
        val d = abs(e.values[0] - last[0]) + abs(e.values[1] - last[1]) + abs(e.values[2] - last[2])
        last = e.values.clone()
        if (armed && d > 6f) triggerAlarm()
    }
    override fun onAccuracyChanged(s: Sensor?, a: Int) {}

    private fun triggerAlarm() {
        if (alarmOn) return
        alarmOn = true
        am.setStreamVolume(AudioManager.STREAM_ALARM,
            am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0)
        try {
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                setDataSource(applicationContext,
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
                isLooping = true
                prepare(); start()
            }
        } catch (e: Exception) { }
        takeSelfies(3)
    }

    private fun stopAlarm() {
        alarmOn = false
        player?.release(); player = null
    }

    // Intruder selfies
    private fun takeSelfies(count: Int) {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return
        val fut = ProcessCameraProvider.getInstance(this)
        fut.addListener({
            try {
                val provider = fut.get()
                val capture = ImageCapture.Builder().build()
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, capture)
                for (i in 0 until count) handler.postDelayed({
                    val dir = getExternalFilesDir("intruders")
                    val f = File(dir, "intruder_${System.currentTimeMillis()}.jpg")
                    capture.takePicture(ImageCapture.OutputFileOptions.Builder(f).build(),
                        ContextCompat.getMainExecutor(this),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(r: ImageCapture.OutputFileResults) {}
                            override fun onError(e: ImageCaptureException) {}
                        })
                }, 1500L * (i + 1))
            } catch (e: Exception) { }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onDestroy() {
        contentResolver.unregisterContentObserver(volObserver)
        unregisterReceiver(unlockReceiver)
        stopAlarm()
        super.onDestroy()
    }
}
