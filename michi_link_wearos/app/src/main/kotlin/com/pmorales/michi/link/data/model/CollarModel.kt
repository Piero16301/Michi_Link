package com.pmorales.michi.link.data.model

import com.google.firebase.Timestamp
import java.util.Date

data class CollarModel(
    val deviceId: String,
    val name: String,
    val isOnline: Boolean = false,
    val hasActiveAlert: Boolean = false,
    val packetLossPct: Double = 0.0,
    val packetsLost: Int = 0,
    val packetsReceived: Int = 0,
    val config: CollarConfig = CollarConfig(),
    val coords: CollarCoords = CollarCoords(),
    val baseCoords: CollarCoords = CollarCoords(),
    val radio: CollarRadio = CollarRadio(),
    val seq: Int = 0,
    val status: CollarStatus = CollarStatus(),
    val lastSeen: Date = Date(),
    val lastAlert: CollarLastAlert? = null,
    val breed: CatBreed = CatBreed.DEFAULT_BREED,
) {
    companion object {
        fun fromFirestore(
            documentId: String,
            data: Map<String, Any?>,
        ): CollarModel {
            val deviceId = (data["device_id"] as? String)?.takeIf { it.isNotBlank() } ?: documentId
            val rawName = (data["name"] as? String)?.trim()
            val name = if (!rawName.isNullOrEmpty()) rawName else deviceId
            val lastSeen = (data["last_seen"] as? Timestamp)?.toDate() ?: Date()

            return CollarModel(
                deviceId = deviceId,
                name = name,
                isOnline = data["is_online"] as? Boolean ?: false,
                hasActiveAlert = data["has_active_alert"] as? Boolean ?: false,
                packetLossPct = (data["packet_loss_pct"] as? Number)?.toDouble() ?: 0.0,
                packetsLost = (data["packets_lost"] as? Number)?.toInt() ?: 0,
                packetsReceived = (data["packets_received"] as? Number)?.toInt() ?: 0,
                config = CollarConfig.fromMap(data["config"] as? Map<*, *>),
                coords = CollarCoords.fromMap(data["coords"] as? Map<*, *>),
                baseCoords = CollarCoords.fromMap(data["base_coords"] as? Map<*, *>),
                radio = CollarRadio.fromMap(data["radio"] as? Map<*, *>),
                seq = (data["seq"] as? Number)?.toInt() ?: 0,
                status = CollarStatus.fromMap(data["status"] as? Map<*, *>),
                lastSeen = lastSeen,
                lastAlert = CollarLastAlert.fromMap(data["last_alert"] as? Map<*, *>),
                breed = CatBreed.fromFirestore(data["breed"] as? String),
            )
        }
    }
}
