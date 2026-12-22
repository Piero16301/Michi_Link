package com.pmorales.michi.link.data.repository

import com.pmorales.michi.link.data.mock.MockCollarData
import com.pmorales.michi.link.data.model.CollarModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

class MockCollarRepository(
    initialCollars: List<CollarModel> = MockCollarData.COLLARS,
) : CollarRepository {
    private val _collarsFlow = MutableStateFlow(initialCollars)

    override fun getCollarStream(deviceId: String): Flow<CollarModel?> =
        _collarsFlow.map { list -> list.firstOrNull { it.deviceId == deviceId } }

    override fun getCollarsStream(deviceIds: List<String>): Flow<List<CollarModel>> =
        _collarsFlow.asStateFlow()

    override fun updateWatchDeviceSettings(
        deviceId: String,
        token: String?,
        enabledCollars: List<String>,
        languageCode: String?,
    ) {
        // No-op en entorno mock
    }
}
