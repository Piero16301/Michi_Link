package com.pmorales.michi.link

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.google.android.gms.wearable.CapabilityClient
import com.google.android.gms.wearable.CapabilityInfo
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService

object MobileWearableBridge {
    const val CHANNEL_NAME = "com.pmorales.michi.link/wearable"
    const val COLLARS_SYNC_PATH = "/michi_link/collars_sync"
    const val LANGUAGE_SYNC_PATH = "/michi_link/language_sync"
    const val WEAR_STATUS_PATH = "/michi_link/wear_status"

    const val MESSAGE_COLLAR_ADDED = "/michi_link/collar_added"
    const val MESSAGE_COLLAR_REMOVED = "/michi_link/collar_removed"
    const val MESSAGE_COLLAR_SELECTED = "/michi_link/collar_selected"
    const val MESSAGE_LANGUAGE_CHANGED = "/michi_link/language_changed"
    const val MESSAGE_REQUEST_SYNC = "/michi_link/request_sync"

    const val KEY_COLLARS = "collars"
    const val KEY_SELECTED_COLLAR_ID = "selected_collar_id"
    const val KEY_LANGUAGE = "language"
    const val KEY_WEAR_ACTIVE = "wear_app_active"
    const val KEY_TIMESTAMP = "timestamp"
    const val WEAR_CAPABILITY = "michi_link_wear_app"

    private const val PREFS_NAME = "michi_wearable_sync_cache"
    private const val PREF_COLLARS_CSV = "collars_csv"
    private const val PREF_SELECTED_ID = "selected_collar_id"
    private const val PREF_LANGUAGE = "language"
    private const val PREF_WEAR_ACTIVE = "wear_app_active"

    var onWatchPresenceChanged: ((Boolean) -> Unit)? = null
    var onWatchSelectedCollar: ((String) -> Unit)? = null
    var onWatchRequestedSync: (() -> Unit)? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    fun saveCachedState(
        context: Context,
        collars: List<String>,
        selectedCollarId: String?,
        languageCode: String? = null,
    ) {
        val editor =
            context
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(PREF_COLLARS_CSV, collars.joinToString(","))
                .putString(PREF_SELECTED_ID, selectedCollarId.orEmpty())
        if (!languageCode.isNullOrBlank()) {
            editor.putString(PREF_LANGUAGE, languageCode.trim().lowercase())
        }
        editor.apply()
    }

    fun saveCachedLanguage(
        context: Context,
        languageCode: String,
    ) {
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(PREF_LANGUAGE, languageCode.trim().lowercase())
            .apply()
    }

    fun getCachedLanguage(context: Context): String? =
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(PREF_LANGUAGE, null)
            ?.takeIf { it.isNotBlank() }

    fun getCachedCollars(context: Context): List<String> {
        val csv =
            context
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(PREF_COLLARS_CSV, "")
                .orEmpty()
        if (csv.isBlank()) return emptyList()
        return csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    fun getCachedSelectedCollarId(context: Context): String? =
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(PREF_SELECTED_ID, null)
            ?.takeIf { it.isNotBlank() }

    fun setCachedWearActive(
        context: Context,
        active: Boolean,
    ) {
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREF_WEAR_ACTIVE, active)
            .apply()
        mainHandler.post {
            onWatchPresenceChanged?.invoke(active)
        }
    }

    fun isCachedWearActive(context: Context): Boolean =
        context
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(PREF_WEAR_ACTIVE, false)

    fun syncCollarsToWatch(
        context: Context,
        collars: List<String>,
        selectedCollarId: String?,
        languageCode: String? = null,
    ) {
        val normalized = collars.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val effectiveLanguage = languageCode?.takeIf { it.isNotBlank() } ?: getCachedLanguage(context)
        saveCachedState(context, normalized, selectedCollarId, effectiveLanguage)

        val putDataMapRequest =
            PutDataMapRequest.create(COLLARS_SYNC_PATH).apply {
                dataMap.putStringArrayList(KEY_COLLARS, ArrayList(normalized))
                dataMap.putString(KEY_SELECTED_COLLAR_ID, selectedCollarId?.trim().orEmpty())
                if (!effectiveLanguage.isNullOrBlank()) {
                    dataMap.putString(KEY_LANGUAGE, effectiveLanguage.trim().lowercase())
                }
                dataMap.putLong(KEY_TIMESTAMP, System.currentTimeMillis())
            }
        val request = putDataMapRequest.asPutDataRequest().setUrgent()
        Wearable.getDataClient(context.applicationContext).putDataItem(request)
    }

    fun syncLanguageToWatch(
        context: Context,
        languageCode: String,
    ) {
        val normalizedLang = languageCode.trim().lowercase()
        if (normalizedLang.isEmpty()) return
        saveCachedLanguage(context, normalizedLang)

        val putDataMapRequest =
            PutDataMapRequest.create(LANGUAGE_SYNC_PATH).apply {
                dataMap.putString(KEY_LANGUAGE, normalizedLang)
                dataMap.putLong(KEY_TIMESTAMP, System.currentTimeMillis())
            }
        val request = putDataMapRequest.asPutDataRequest().setUrgent()
        Wearable.getDataClient(context.applicationContext).putDataItem(request)

        // Also update the main collars_sync DataItem with the new language
        syncCollarsToWatch(
            context = context,
            collars = getCachedCollars(context),
            selectedCollarId = getCachedSelectedCollarId(context),
            languageCode = normalizedLang,
        )

        sendMessageToWatch(context, MESSAGE_LANGUAGE_CHANGED, normalizedLang)
    }

    fun sendMessageToWatch(
        context: Context,
        path: String,
        payload: String,
    ) {
        val appContext = context.applicationContext
        val bytes = payload.trim().toByteArray(Charsets.UTF_8)
        Wearable
            .getNodeClient(appContext)
            .connectedNodes
            .addOnSuccessListener { nodes ->
                val messageClient = Wearable.getMessageClient(appContext)
                for (node in nodes) {
                    messageClient.sendMessage(node.id, path, bytes)
                }
            }
    }

    fun checkWearAppPresent(
        context: Context,
        callback: (Boolean) -> Unit,
    ) {
        val appContext = context.applicationContext
        Wearable
            .getCapabilityClient(appContext)
            .getCapability(WEAR_CAPABILITY, CapabilityClient.FILTER_ALL)
            .addOnSuccessListener { capabilityInfo ->
                val hasCapabilityNode = capabilityInfo.nodes.isNotEmpty()
                if (hasCapabilityNode) {
                    setCachedWearActive(appContext, true)
                    callback(true)
                } else {
                    val uri =
                        Uri
                            .Builder()
                            .scheme("wear")
                            .path(WEAR_STATUS_PATH)
                            .build()
                    Wearable
                        .getDataClient(appContext)
                        .getDataItems(uri)
                        .addOnSuccessListener { items ->
                            var activeFromDataItem = false
                            try {
                                for (item in items) {
                                    if (item.uri.path == WEAR_STATUS_PATH) {
                                        val map = DataMapItem.fromDataItem(item).dataMap
                                        if (map.getBoolean(KEY_WEAR_ACTIVE, false)) {
                                            activeFromDataItem = true
                                        }
                                    }
                                }
                            } finally {
                                items.release()
                            }
                            setCachedWearActive(appContext, activeFromDataItem)
                            callback(activeFromDataItem)
                        }.addOnFailureListener {
                            callback(isCachedWearActive(appContext))
                        }
                }
            }.addOnFailureListener {
                callback(isCachedWearActive(appContext))
            }
    }

    fun notifyWatchSelectedCollar(deviceId: String) {
        mainHandler.post {
            onWatchSelectedCollar?.invoke(deviceId)
        }
    }

    fun notifyWatchRequestedSync(context: Context) {
        val cachedCollars = getCachedCollars(context)
        val cachedSelected = getCachedSelectedCollarId(context)
        if (cachedCollars.isNotEmpty()) {
            syncCollarsToWatch(context, cachedCollars, cachedSelected)
        }
        mainHandler.post {
            onWatchRequestedSync?.invoke()
        }
    }
}

class MobileWearableListenerService : WearableListenerService() {
    override fun onDataChanged(dataEvents: DataEventBuffer) {
        super.onDataChanged(dataEvents)
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED &&
                event.dataItem.uri.path == MobileWearableBridge.WEAR_STATUS_PATH
            ) {
                val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                val isActive = dataMap.getBoolean(MobileWearableBridge.KEY_WEAR_ACTIVE, true)
                MobileWearableBridge.setCachedWearActive(applicationContext, isActive)
            } else if (event.type == DataEvent.TYPE_DELETED &&
                event.dataItem.uri.path == MobileWearableBridge.WEAR_STATUS_PATH
            ) {
                MobileWearableBridge.setCachedWearActive(applicationContext, false)
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        when (messageEvent.path) {
            MobileWearableBridge.MESSAGE_REQUEST_SYNC -> {
                MobileWearableBridge.setCachedWearActive(applicationContext, true)
                MobileWearableBridge.notifyWatchRequestedSync(applicationContext)
            }
            MobileWearableBridge.MESSAGE_COLLAR_SELECTED -> {
                val selectedId = messageEvent.data.toString(Charsets.UTF_8).trim()
                if (selectedId.isNotEmpty()) {
                    MobileWearableBridge.notifyWatchSelectedCollar(selectedId)
                }
            }
        }
    }

    override fun onCapabilityChanged(capabilityInfo: CapabilityInfo) {
        super.onCapabilityChanged(capabilityInfo)
        if (capabilityInfo.name == MobileWearableBridge.WEAR_CAPABILITY) {
            val isPresent = capabilityInfo.nodes.isNotEmpty()
            MobileWearableBridge.setCachedWearActive(applicationContext, isPresent)
            if (isPresent) {
                MobileWearableBridge.notifyWatchRequestedSync(applicationContext)
            }
        }
    }
}
