package com.example.antitheft

import android.Manifest
import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.content.ContextCompat

class MainActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 120, 48, 48)
        }
        fun btn(t: String, a: () -> Unit) =
            root.addView(Button(this).apply { text = t; setOnClickListener { a() } })

        btn("1. Permissions do") {
            requestPermissions(arrayOf(Manifest.permission.CAMERA,
                Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        btn("2. Device Admin ON karo") {
            startActivity(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).putExtra(
                DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                ComponentName(this, AdminReceiver::class.java)))
        }
        btn("3. Guard ARM karo") {
            getSharedPreferences("p", 0).edit().putBoolean("armed", true).apply()
            ContextCompat.startForegroundService(this, Intent(this, GuardService::class.java))
            Toast.makeText(this, "Guard ARMED", Toast.LENGTH_SHORT).show()
        }
        btn("Guard DISARM karo") {
            getSharedPreferences("p", 0).edit().putBoolean("armed", false).apply()
            Toast.makeText(this, "Guard DISARMED", Toast.LENGTH_SHORT).show()
        }
        setContentView(root)
    }
}
