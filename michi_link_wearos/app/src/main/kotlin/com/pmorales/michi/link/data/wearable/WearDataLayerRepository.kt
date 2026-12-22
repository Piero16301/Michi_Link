package com.pmorales.michi.link.data.wearable

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.pmorales.michi.link.config.AppConfig
import com.pmorales.michi.link.data.local.CollarsDataStore
import com.pmorales.michi.link.data.remote.FirestoreRepository
import com.pmorales.michi.link.data.remote.WearNotificationRepository
import kotlinx.coroutines.tasks.await

class WearDataLayerRepository(
    context: Context,
    private val collarsDataStore: CollarsDataStore = CollarsDataStore(context.applicationContext),
    private val notificationRepository: WearNotificationRepository =
        WearNotificationRepository(
            collarRepository = if (AppConfig.isMock) null else FirestoreRepository(context = context.applicationContext),
            collarsDataStore = collarsDataStore,
        ),
) {
    private val appContext = context.applicationContext
    private val dataClient by lazy { Wearable.getDataClient(appContext) }
    private val messageClient by lazy { Wearable.getMessageClient(appContext) }
    private val nodeClient by lazy { Wearable.getNodeClient(appContext) }

    companion object {
        private const val TAG = "WearDataLayerRepo"
    }

    /**
     * Announces to the paired mobile device that the Wear OS app is installed and active
     * so the mobile app omits redundant push notifications.
     */
    suspend fun announceWearPresence(subscribedCollars: List<String>) {
        try {
            val request =
                PutDataMapRequest.create(DataLayerConstants.WEAR_STATUS_PATH).apply {
                    dataMap.putBoolean(DataLayerConstants.KEY_WEAR_ACTIVE, true)
                    dataMap.putStringArrayList(
                        DataLayerConstants.KEY_SUBSCRIBED_COLLARS,
                        ArrayList(subscribedCollars),
                    )
                    dataMap.putLong(DataLayerConstants.KEY_TIMESTAMP, System.currentTimeMillis())
                }.asPutDataRequest().setUrgent()

            dataClient.putDataItem(request).await()
        } catch (e: Exception) {
            Log.w(TAG, "Unable to publish wear status DataItem", e)
        }
    }

    /**
     * Reads any existing `/michi_link/collars_sync` DataItem already in the Wearable Data Layer
     * and requests an explicit sync from connected phone nodes.
     */
    suspend fun fetchInitialSyncFromDataLayer() {
        try {
            val uri =
                Uri.Builder()
                    .scheme("wear")
                    .path(DataLayerConstants.COLLARS_SYNC_PATH)
                    .build()
            val dataItems = dataClient.getDataItems(uri).await()
            try {
                for (item in dataItems) {
                    if (item.uri.path == DataLayerConstants.COLLARS_SYNC_PATH) {
                        val dataMap = DataMapItem.fromDataItem(item).dataMap
                        val collars =
                            dataMap.getStringArrayList(DataLayerConstants.KEY_COLLARS)?.toList()
                                ?: emptyList()
                        val selectedId =
                            dataMap.getString(DataLayerConstants.KEY_SELECTED_COLLAR_ID)
                        val language =
                            dataMap.getString(DataLayerConstants.KEY_LANGUAGE)
                        val diff = collarsDataStore.updateSyncedCollars(collars, selectedId, language)
                        notificationRepository.applySyncDiff(diff)
                    } else if (item.uri.path == DataLayerConstants.LANGUAGE_SYNC_PATH) {
                        val dataMap = DataMapItem.fromDataItem(item).dataMap
                        val language = dataMap.getString(DataLayerConstants.KEY_LANGUAGE)
                        if (!language.isNullOrBlank()) {
                            collarsDataStore.saveLanguage(language)
                        }
                    }
                }
            } finally {
                dataItems.release()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to query existing DataItems", e)
        }

        val currentSnapshot = collarsDataStore.getSnapshot()
        announceWearPresence(currentSnapshot.collars)
        requestSyncFromPhone()
    }

    suspend fun requestSyncFromPhone() {
        try {
            val nodes = nodeClient.connectedNodes.await()
            for (node in nodes) {
                messageClient
                    .sendMessage(
                        node.id,
                        DataLayerConstants.MESSAGE_REQUEST_SYNC,
                        ByteArray(0),
                    )
                    .await()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to send sync request to phone", e)
        }
    }

    suspend fun notifySelectedCollarToPhone(deviceId: String) {
        try {
            val nodes = nodeClient.connectedNodes.await()
            val payload = deviceId.trim().toByteArray(Charsets.UTF_8)
            for (node in nodes) {
                messageClient
                    .sendMessage(
                        node.id,
                        DataLayerConstants.MESSAGE_COLLAR_SELECTED,
                        payload,
                    )
                    .await()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to send selected collar to phone", e)
        }
    }

    suspend fun handleDataEvents(dataEvents: DataEventBuffer) {
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED) {
                when (event.dataItem.uri.path) {
                    DataLayerConstants.COLLARS_SYNC_PATH -> {
                        val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                        val collars =
                            dataMap.getStringArrayList(DataLayerConstants.KEY_COLLARS)?.toList()
                                ?: emptyList()
                        val selectedId = dataMap.getString(DataLayerConstants.KEY_SELECTED_COLLAR_ID)
                        val language = dataMap.getString(DataLayerConstants.KEY_LANGUAGE)

                        val diff = collarsDataStore.updateSyncedCollars(collars, selectedId, language)
                        notificationRepository.applySyncDiff(diff)
                        announceWearPresence(diff.currentCollars)
                    }
                    DataLayerConstants.LANGUAGE_SYNC_PATH -> {
                        val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                        val language = dataMap.getString(DataLayerConstants.KEY_LANGUAGE)
                        if (!language.isNullOrBlank()) {
                            collarsDataStore.saveLanguage(language)
                        }
                    }
                }
            }
        }
    }

    suspend fun handleMessageEvent(messageEvent: MessageEvent) {
        val payload = messageEvent.data.toString(Charsets.UTF_8).trim()
        when (messageEvent.path) {
            DataLayerConstants.MESSAGE_COLLAR_ADDED -> {
                if (payload.isNotEmpty()) {
                    val wasAdded = collarsDataStore.addCollar(payload)
                    notificationRepository.subscribeToCollarTopic(payload)
                    if (wasAdded) {
                        val snapshot = collarsDataStore.getSnapshot()
                        announceWearPresence(snapshot.collars)
                    }
                }
            }
            DataLayerConstants.MESSAGE_COLLAR_REMOVED -> {
                if (payload.isNotEmpty()) {
                    val wasRemoved = collarsDataStore.removeCollar(payload)
                    notificationRepository.unsubscribeFromCollarTopic(payload)
                    if (wasRemoved) {
                        val snapshot = collarsDataStore.getSnapshot()
                        announceWearPresence(snapshot.collars)
                    }
                }
            }
            DataLayerConstants.MESSAGE_COLLAR_SELECTED -> {
                if (payload.isNotEmpty()) {
                    collarsDataStore.selectCollar(payload)
                }
            }
            DataLayerConstants.MESSAGE_LANGUAGE_CHANGED -> {
                if (payload.isNotEmpty()) {
                    collarsDataStore.saveLanguage(payload)
                }
            }
        }
    }
}
