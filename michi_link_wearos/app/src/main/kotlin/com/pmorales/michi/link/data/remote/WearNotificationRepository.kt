package com.pmorales.michi.link.data.remote

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.pmorales.michi.link.data.local.CollarSyncDiff
import com.pmorales.michi.link.data.local.CollarsDataStore
import com.pmorales.michi.link.data.repository.CollarRepository
import kotlinx.coroutines.tasks.await

class WearNotificationRepository(
    private val messaging: FirebaseMessaging = FirebaseMessaging.getInstance(),
    private val collarRepository: CollarRepository? = null,
    private val collarsDataStore: CollarsDataStore? = null,
) {
    companion object {
        private const val TAG = "WearNotificationRepo"
        const val ALL_DEVICES_TOPIC = "all-devices"
        const val WEAR_OS_TOPIC = "platform-wearos"

        fun collarTopic(deviceId: String): String = deviceId.trim()
    }

    @Suppress("DEPRECATION")
    suspend fun getToken(): String? =
        try {
            messaging.token.await()
        } catch (e: Exception) {
            Log.w(TAG, "Unable to fetch FCM token on Wear OS", e)
            null
        }

    suspend fun subscribeToCollarTopic(deviceId: String) {
        val topic = collarTopic(deviceId)
        if (topic.isEmpty()) return
        try {
            messaging.subscribeToTopic(topic).await()
            Log.d(TAG, "Subscribed watch to collar topic: $topic")
        } catch (e: Exception) {
            Log.w(TAG, "Error subscribing to topic $topic", e)
        }
    }

    suspend fun unsubscribeFromCollarTopic(deviceId: String) {
        val topic = collarTopic(deviceId)
        if (topic.isEmpty()) return
        try {
            messaging.unsubscribeFromTopic(topic).await()
            Log.d(TAG, "Unsubscribed watch from collar topic: $topic")
        } catch (e: Exception) {
            Log.w(TAG, "Error unsubscribing from topic $topic", e)
        }
    }

    suspend fun applySyncDiff(
        diff: CollarSyncDiff,
        deviceId: String? = null,
        languageCode: String? = null,
    ) {
        try {
            messaging.subscribeToTopic(ALL_DEVICES_TOPIC).await()
            messaging.subscribeToTopic(WEAR_OS_TOPIC).await()
        } catch (_: Exception) {
        }

        for (addedId in diff.added) {
            subscribeToCollarTopic(addedId)
        }
        for (removedId in diff.removed) {
            unsubscribeFromCollarTopic(removedId)
        }
        // Ensure all current collars are subscribed
        for (collarId in diff.currentCollars) {
            subscribeToCollarTopic(collarId)
        }

        val resolvedDeviceId = deviceId?.trim()?.takeIf { it.isNotEmpty() }
            ?: collarsDataStore?.getOrCreateDeviceId()
        if (!resolvedDeviceId.isNullOrBlank()) {
            val token = getToken()
            val resolvedLanguage = languageCode ?: collarsDataStore?.getSnapshot()?.languageCode
            collarRepository?.updateWatchDeviceSettings(
                deviceId = resolvedDeviceId,
                token = token,
                enabledCollars = diff.currentCollars,
                languageCode = resolvedLanguage,
            )
        }
    }

    suspend fun syncAllTopics(
        currentCollars: List<String>,
        deviceId: String? = null,
        languageCode: String? = null,
    ) {
        applySyncDiff(
            diff = CollarSyncDiff(
                added = currentCollars,
                removed = emptyList(),
                currentCollars = currentCollars,
            ),
            deviceId = deviceId,
            languageCode = languageCode,
        )
    }
}
