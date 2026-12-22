package com.pmorales.michi.link

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private var wearableChannel: MethodChannel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        createNotificationChannel()
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val channel =
            MethodChannel(
                flutterEngine.dartExecutor.binaryMessenger,
                MobileWearableBridge.CHANNEL_NAME,
            )
        wearableChannel = channel

        MobileWearableBridge.onWatchPresenceChanged = { isPresent ->
            channel.invokeMethod("onWatchAppPresenceChanged", isPresent)
        }
        MobileWearableBridge.onWatchSelectedCollar = { deviceId ->
            channel.invokeMethod("onWatchSelectedCollar", deviceId)
        }
        MobileWearableBridge.onWatchRequestedSync = {
            channel.invokeMethod("onWatchRequestedSync", null)
        }

        channel.setMethodCallHandler { call, result ->
            when (call.method) {
                "syncCollars" -> {
                    val collars =
                        call.argument<List<String>>("collars") ?: emptyList()
                    val selectedId = call.argument<String>("selectedCollarId")
                    val language = call.argument<String>("language")
                    MobileWearableBridge.syncCollarsToWatch(
                        applicationContext,
                        collars,
                        selectedId,
                        language,
                    )
                    result.success(true)
                }
                "notifyLanguageChanged" -> {
                    val language = call.argument<String>("language").orEmpty()
                    if (language.isNotBlank()) {
                        MobileWearableBridge.syncLanguageToWatch(applicationContext, language)
                    }
                    result.success(true)
                }
                "notifyCollarAdded" -> {
                    val deviceId = call.argument<String>("deviceId").orEmpty()
                    val collars =
                        call.argument<List<String>>("collars") ?: emptyList()
                    val selectedId = call.argument<String>("selectedCollarId")
                    MobileWearableBridge.syncCollarsToWatch(
                        applicationContext,
                        collars,
                        selectedId,
                    )
                    if (deviceId.isNotEmpty()) {
                        MobileWearableBridge.sendMessageToWatch(
                            applicationContext,
                            MobileWearableBridge.MESSAGE_COLLAR_ADDED,
                            deviceId,
                        )
                    }
                    result.success(true)
                }
                "notifyCollarRemoved" -> {
                    val deviceId = call.argument<String>("deviceId").orEmpty()
                    val collars =
                        call.argument<List<String>>("collars") ?: emptyList()
                    val selectedId = call.argument<String>("selectedCollarId")
                    MobileWearableBridge.syncCollarsToWatch(
                        applicationContext,
                        collars,
                        selectedId,
                    )
                    if (deviceId.isNotEmpty()) {
                        MobileWearableBridge.sendMessageToWatch(
                            applicationContext,
                            MobileWearableBridge.MESSAGE_COLLAR_REMOVED,
                            deviceId,
                        )
                    }
                    result.success(true)
                }
                "notifyCollarSelected" -> {
                    val selectedId = call.argument<String>("selectedCollarId").orEmpty()
                    val collars =
                        call.argument<List<String>>("collars")
                            ?: MobileWearableBridge.getCachedCollars(applicationContext)
                    MobileWearableBridge.syncCollarsToWatch(
                        applicationContext,
                        collars,
                        selectedId,
                    )
                    if (selectedId.isNotEmpty()) {
                        MobileWearableBridge.sendMessageToWatch(
                            applicationContext,
                            MobileWearableBridge.MESSAGE_COLLAR_SELECTED,
                            selectedId,
                        )
                    }
                    result.success(true)
                }
                "isWatchAppPresent" -> {
                    MobileWearableBridge.checkWearAppPresent(applicationContext) { isPresent ->
                        result.success(isPresent)
                    }
                }
                else -> result.notImplemented()
            }
        }
    }

    override fun onDestroy() {
        MobileWearableBridge.onWatchPresenceChanged = null
        MobileWearableBridge.onWatchSelectedCollar = null
        MobileWearableBridge.onWatchRequestedSync = null
        wearableChannel?.setMethodCallHandler(null)
        wearableChannel = null
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val criticalChannel = NotificationChannel(
                "michi_critical_channel",
                "Alertas Críticas de Collares",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificaciones de geocerca y batería crítica"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 200, 500, 200, 500)
                setShowBadge(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            val warningChannel = NotificationChannel(
                "michi_warning_channel",
                "Advertencias de Collares",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Advertencias de batería baja, señal débil y pérdida de GPS"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 250, 200, 250)
                setShowBadge(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            }

            val infoChannel = NotificationChannel(
                "michi_info_channel",
                "Información de Collares",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notificaciones informativas de estado y reconexión"
                enableVibration(true)
                setShowBadge(true)
            }

            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(criticalChannel)
            notificationManager.createNotificationChannel(warningChannel)
            notificationManager.createNotificationChannel(infoChannel)
        }
    }
}
