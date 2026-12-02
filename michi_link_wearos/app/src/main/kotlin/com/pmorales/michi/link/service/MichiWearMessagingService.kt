package com.pmorales.michi.link.service

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.pmorales.michi.link.MainActivity
import com.pmorales.michi.link.MichiWearApplication
import com.pmorales.michi.link.R
import com.pmorales.michi.link.data.local.CollarsDataStore
import com.pmorales.michi.link.data.remote.FirestoreRepository
import com.pmorales.michi.link.data.remote.WearNotificationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MichiWearMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val collarsStore = CollarsDataStore(applicationContext)
        val firestoreRepo = FirestoreRepository(context = applicationContext)
        val notificationRepo =
            WearNotificationRepository(
                collarRepository = firestoreRepo,
                collarsDataStore = collarsStore,
            )

        serviceScope.launch {
            val snapshot = collarsStore.getSnapshot()
            val deviceId = collarsStore.getOrCreateDeviceId()
            firestoreRepo.updateWatchDeviceSettings(
                deviceId = deviceId,
                token = token,
                enabledCollars = snapshot.collars,
                languageCode = snapshot.languageCode,
            )
            notificationRepo.syncAllTopics(
                currentCollars = snapshot.collars,
                deviceId = deviceId,
                languageCode = snapshot.languageCode,
            )
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val title =
            message.notification?.title
                ?: message.data["title"]
                ?: getString(R.string.app_name)
        val body =
            message.notification?.body
                ?: message.data["body"]
                ?: ""
        if (title.isBlank() && body.isBlank()) return

        val deviceId = message.data["device_id"]?.trim().orEmpty()
        val incomingChannel = message.notification?.channelId ?: message.data["channel_id"]

        val channelId =
            when (incomingChannel) {
                MichiWearApplication.CRITICAL_CHANNEL_ID -> MichiWearApplication.CRITICAL_CHANNEL_ID
                MichiWearApplication.WARNING_CHANNEL_ID -> MichiWearApplication.WARNING_CHANNEL_ID
                else -> MichiWearApplication.INFO_CHANNEL_ID
            }

        val priority =
            when (channelId) {
                MichiWearApplication.CRITICAL_CHANNEL_ID -> NotificationCompat.PRIORITY_MAX
                MichiWearApplication.WARNING_CHANNEL_ID -> NotificationCompat.PRIORITY_HIGH
                else -> NotificationCompat.PRIORITY_DEFAULT
            }

        val tapIntent =
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (deviceId.isNotEmpty()) {
                    putExtra(MainActivity.EXTRA_DEVICE_ID, deviceId)
                }
            }

        val pendingIntent =
            PendingIntent.getActivity(
                this,
                deviceId.hashCode(),
                tapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val notification =
            NotificationCompat.Builder(this, channelId)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(priority)
                .setColor(0xFF06224E.toInt())
                .setAutoCancel(true)
                .setLocalOnly(true) // Never bridge watch notifications back to phone
                .setContentIntent(pendingIntent)
                .build()

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            val manager = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager
            val notificationId =
                if (deviceId.isNotEmpty()) {
                    deviceId.hashCode()
                } else {
                    (System.currentTimeMillis() % 100000).toInt()
                }
            manager?.notify(notificationId, notification)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
