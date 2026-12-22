package com.pmorales.michi.link.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.wearable.DataClient
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.Wearable
import com.pmorales.michi.link.config.AppConfig
import com.pmorales.michi.link.data.local.CollarsDataStore
import com.pmorales.michi.link.data.mock.MockCollarData
import com.pmorales.michi.link.data.model.CollarModel
import com.pmorales.michi.link.data.remote.FirestoreRepository
import com.pmorales.michi.link.data.remote.WearNotificationRepository
import com.pmorales.michi.link.data.repository.CollarRepository
import com.pmorales.michi.link.data.repository.MockCollarRepository
import com.pmorales.michi.link.data.wearable.WearDataLayerRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MichiWearUiState(
    val collars: List<CollarModel> = emptyList(),
    val selectedCollarId: String? = null,
    val selectedCollar: CollarModel? = null,
    val languageCode: String = CollarsDataStore.DEFAULT_LANGUAGE,
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MichiWearViewModel(
    application: Application,
) : AndroidViewModel(application),
    DataClient.OnDataChangedListener,
    MessageClient.OnMessageReceivedListener {
    private val appContext = application.applicationContext
    private val collarsDataStore = CollarsDataStore(appContext)
    private val collarRepository: CollarRepository =
        if (AppConfig.isMock) {
            MockCollarRepository()
        } else {
            FirestoreRepository(context = appContext)
        }
    private val notificationRepository =
        WearNotificationRepository(
            collarRepository = if (AppConfig.isMock) null else collarRepository,
            collarsDataStore = collarsDataStore,
        )
    private val dataLayerRepository =
        WearDataLayerRepository(
            context = appContext,
            collarsDataStore = collarsDataStore,
            notificationRepository = notificationRepository,
        )

    private val dataClient by lazy { Wearable.getDataClient(appContext) }
    private val messageClient by lazy { Wearable.getMessageClient(appContext) }

    val uiState: StateFlow<MichiWearUiState> =
        if (AppConfig.isMock) {
            collarsDataStore.stateFlow.map { stored ->
                val mockCollars = MockCollarData.COLLARS
                val effectiveSelectedId =
                    when {
                        stored.selectedCollarId != null &&
                            mockCollars.any { it.deviceId == stored.selectedCollarId } ->
                            stored.selectedCollarId
                        mockCollars.isNotEmpty() -> mockCollars.first().deviceId
                        else -> null
                    }
                val selectedModel =
                    mockCollars.firstOrNull { it.deviceId == effectiveSelectedId }
                        ?: mockCollars.firstOrNull()

                MichiWearUiState(
                    collars = mockCollars,
                    selectedCollarId = effectiveSelectedId,
                    selectedCollar = selectedModel,
                    languageCode = stored.languageCode,
                    isLoading = false,
                )
            }.stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue =
                    MichiWearUiState(
                        collars = MockCollarData.COLLARS,
                        selectedCollarId = MockCollarData.COLLARS.first().deviceId,
                        selectedCollar = MockCollarData.COLLARS.first(),
                        isLoading = false,
                    ),
            )
        } else {
            collarsDataStore.stateFlow
                .flatMapLatest { stored ->
                    if (stored.collars.isEmpty()) {
                        kotlinx.coroutines.flow.flowOf(
                            MichiWearUiState(
                                collars = emptyList(),
                                selectedCollarId = null,
                                selectedCollar = null,
                                languageCode = stored.languageCode,
                                isLoading = false,
                            ),
                        )
                    } else {
                        collarRepository.getCollarsStream(stored.collars).map { collarModels ->
                            val effectiveSelectedId =
                                when {
                                    stored.selectedCollarId != null &&
                                        collarModels.any { it.deviceId == stored.selectedCollarId } ->
                                        stored.selectedCollarId
                                    collarModels.isNotEmpty() -> collarModels.first().deviceId
                                    else -> stored.selectedCollarId
                                }
                            val selectedModel =
                                collarModels.firstOrNull { it.deviceId == effectiveSelectedId }
                                    ?: collarModels.firstOrNull()

                            if (stored.selectedCollarId.isNullOrBlank() && effectiveSelectedId != null) {
                                collarsDataStore.selectCollar(effectiveSelectedId)
                            }

                            MichiWearUiState(
                                collars = collarModels,
                                selectedCollarId = effectiveSelectedId,
                                selectedCollar = selectedModel,
                                languageCode = stored.languageCode,
                                isLoading = false,
                            )
                        }
                    }
                }.stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = MichiWearUiState(isLoading = true),
                )
        }

    init {
        if (!AppConfig.isMock) {
            dataClient.addListener(this)
            messageClient.addListener(this)

            viewModelScope.launch {
                dataLayerRepository.fetchInitialSyncFromDataLayer()
                val snapshot = collarsDataStore.getSnapshot()
                notificationRepository.syncAllTopics(snapshot.collars)
            }
        }
    }

    fun selectCollar(deviceId: String) {
        val trimmed = deviceId.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            collarsDataStore.selectCollar(trimmed)
            if (!AppConfig.isMock) {
                dataLayerRepository.notifySelectedCollarToPhone(trimmed)
            }
        }
    }

    fun requestPhoneSync() {
        if (!AppConfig.isMock) {
            viewModelScope.launch {
                dataLayerRepository.fetchInitialSyncFromDataLayer()
            }
        }
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        if (AppConfig.isMock) return
        val collarEventsCopy = mutableListOf<Triple<List<String>, String?, String?>>()
        val languageEventsCopy = mutableListOf<String>()
        for (event in dataEvents) {
            when (event.dataItem.uri.path) {
                com.pmorales.michi.link.data.wearable.DataLayerConstants.COLLARS_SYNC_PATH -> {
                    val dataMap =
                        com.google.android.gms.wearable.DataMapItem
                            .fromDataItem(event.dataItem)
                            .dataMap
                    val collars =
                        dataMap.getStringArrayList(
                            com.pmorales.michi.link.data.wearable.DataLayerConstants.KEY_COLLARS,
                        )?.toList() ?: emptyList()
                    val selectedId =
                        dataMap.getString(
                            com.pmorales.michi.link.data.wearable.DataLayerConstants.KEY_SELECTED_COLLAR_ID,
                        )
                    val language =
                        dataMap.getString(
                            com.pmorales.michi.link.data.wearable.DataLayerConstants.KEY_LANGUAGE,
                        )
                    collarEventsCopy.add(Triple(collars, selectedId, language))
                }
                com.pmorales.michi.link.data.wearable.DataLayerConstants.LANGUAGE_SYNC_PATH -> {
                    val dataMap =
                        com.google.android.gms.wearable.DataMapItem
                            .fromDataItem(event.dataItem)
                            .dataMap
                    val language =
                        dataMap.getString(
                            com.pmorales.michi.link.data.wearable.DataLayerConstants.KEY_LANGUAGE,
                        )
                    if (!language.isNullOrBlank()) {
                        languageEventsCopy.add(language)
                    }
                }
            }
        }
        if (collarEventsCopy.isNotEmpty() || languageEventsCopy.isNotEmpty()) {
            viewModelScope.launch {
                for (lang in languageEventsCopy) {
                    collarsDataStore.saveLanguage(lang)
                }
                for ((collars, selectedId, language) in collarEventsCopy) {
                    val diff = collarsDataStore.updateSyncedCollars(collars, selectedId, language)
                    notificationRepository.applySyncDiff(diff)
                    dataLayerRepository.announceWearPresence(diff.currentCollars)
                }
            }
        }
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (AppConfig.isMock) return
        viewModelScope.launch {
            dataLayerRepository.handleMessageEvent(messageEvent)
        }
    }

    override fun onCleared() {
        if (!AppConfig.isMock) {
            dataClient.removeListener(this)
            messageClient.removeListener(this)
        }
        super.onCleared()
    }
}
