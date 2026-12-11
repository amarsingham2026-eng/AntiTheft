package com.example.antitheft

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AdminReceiver : DeviceAdminReceiver() {
    // Galat PIN/pattern par alarm + selfie
    override fun onPasswordFailed(context: Context, intent: Intent) {
        try {
            ContextCompat.startForegroundService(context,
                Intent(context, GuardService::class.java).setAction("ALARM"))
        } catch (e: Exception) { }
    }
}
