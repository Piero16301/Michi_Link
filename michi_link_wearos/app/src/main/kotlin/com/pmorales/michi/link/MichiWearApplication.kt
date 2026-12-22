package com.pmorales.michi.link

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import com.google.firebase.FirebaseApp

class MichiWearApplication : Application() {
    companion object {
        const val CRITICAL_CHANNEL_ID = "michi_critical_channel"
        const val WARNING_CHANNEL_ID = "michi_warning_channel"
        const val INFO_CHANNEL_ID = "michi_info_channel"
    }

    override fun onCreate() {
        super.onCreate()
        FirebaseApp.initializeApp(this)
        createNotificationChannels()
    }

    fun createNotificationChannels() {
        val notificationManager =
            getSystemService(NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val criticalChannel =
            NotificationChannel(
                CRITICAL_CHANNEL_ID,
                getString(R.string.channel_critical_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = getString(R.string.channel_critical_desc)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500, 200, 500)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

        val warningChannel =
            NotificationChannel(
                WARNING_CHANNEL_ID,
                getString(R.string.channel_warning_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = getString(R.string.channel_warning_desc)
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 200, 250)
                setShowBadge(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

        val infoChannel =
            NotificationChannel(
                INFO_CHANNEL_ID,
                getString(R.string.channel_info_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = getString(R.string.channel_info_desc)
                enableVibration(true)
                setShowBadge(true)
            }

        notificationManager.createNotificationChannel(criticalChannel)
        notificationManager.createNotificationChannel(warningChannel)
        notificationManager.createNotificationChannel(infoChannel)
    }
}
