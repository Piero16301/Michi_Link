package com.pmorales.michi.link.data.model

import com.google.firebase.Timestamp
import java.util.Date

data class CollarLastAlert(
    val severity: String = "UNKNOWN",
    val type: String = "UNKNOWN",
    val value: Double = 0.0,
    val timestamp: Date = Date(),
) {
    companion object {
        fun fromMap(map: Map<*, *>?): CollarLastAlert? {
            if (map == null) return null
            val ts = (map["timestamp"] as? Timestamp)?.toDate() ?: Date()
            return CollarLastAlert(
                severity = map["severity"] as? String ?: "UNKNOWN",
                type = map["type"] as? String ?: "UNKNOWN",
                value = (map["value"] as? Number)?.toDouble() ?: 0.0,
                timestamp = ts,
            )
        }
    }
}
