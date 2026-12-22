package com.pmorales.michi.link.data.repository

import com.pmorales.michi.link.data.model.CollarModel
import kotlinx.coroutines.flow.Flow

interface CollarRepository {
    fun getCollarStream(deviceId: String): Flow<CollarModel?>
    fun getCollarsStream(deviceIds: List<String>): Flow<List<CollarModel>>
    fun updateWatchDeviceSettings(
        deviceId: String,
        token: String?,
        enabledCollars: List<String>,
        languageCode: String? = null,
    )
}
