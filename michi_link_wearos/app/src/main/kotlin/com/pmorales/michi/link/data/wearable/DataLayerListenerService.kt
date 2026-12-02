package com.pmorales.michi.link.data.wearable

import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DataLayerListenerService : WearableListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val dataLayerRepository by lazy { WearDataLayerRepository(applicationContext) }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        super.onDataChanged(dataEvents)
        // Snapshot the data items before launching coroutine as DataEventBuffer is closed on return
        val collarEventsCopy = mutableListOf<Triple<List<String>, String?, String?>>()
        val languageEventsCopy = mutableListOf<String>()
        for (event in dataEvents) {
            when (event.dataItem.uri.path) {
                DataLayerConstants.COLLARS_SYNC_PATH -> {
                    val dataMap =
                        com.google.android.gms.wearable.DataMapItem
                            .fromDataItem(event.dataItem)
                            .dataMap
                    val collars =
                        dataMap.getStringArrayList(DataLayerConstants.KEY_COLLARS)?.toList()
                            ?: emptyList()
                    val selectedId = dataMap.getString(DataLayerConstants.KEY_SELECTED_COLLAR_ID)
                    val language = dataMap.getString(DataLayerConstants.KEY_LANGUAGE)
                    collarEventsCopy.add(Triple(collars, selectedId, language))
                }
                DataLayerConstants.LANGUAGE_SYNC_PATH -> {
                    val dataMap =
                        com.google.android.gms.wearable.DataMapItem
                            .fromDataItem(event.dataItem)
                            .dataMap
                    val language = dataMap.getString(DataLayerConstants.KEY_LANGUAGE)
                    if (!language.isNullOrBlank()) {
                        languageEventsCopy.add(language)
                    }
                }
            }
        }

        if (collarEventsCopy.isNotEmpty() || languageEventsCopy.isNotEmpty()) {
            val collarsStore =
                com.pmorales.michi.link.data.local
                    .CollarsDataStore(applicationContext)
            val notificationRepo =
                com.pmorales.michi.link.data.remote.WearNotificationRepository(
                    collarRepository =
                        if (com.pmorales.michi.link.config.AppConfig.isMock) {
                            null
                        } else {
                            com.pmorales.michi.link.data.remote
                                .FirestoreRepository(context = applicationContext)
                        },
                    collarsDataStore = collarsStore,
                )
            serviceScope.launch {
                for (lang in languageEventsCopy) {
                    collarsStore.saveLanguage(lang)
                }
                for ((collars, selectedId, language) in collarEventsCopy) {
                    val diff = collarsStore.updateSyncedCollars(collars, selectedId, language)
                    notificationRepo.applySyncDiff(diff)
                    dataLayerRepository.announceWearPresence(diff.currentCollars)
                }
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        serviceScope.launch {
            dataLayerRepository.handleMessageEvent(messageEvent)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
