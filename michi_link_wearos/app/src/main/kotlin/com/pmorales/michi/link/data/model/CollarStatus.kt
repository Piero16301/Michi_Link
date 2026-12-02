package com.pmorales.michi.link.data.model

data class CollarStatus(
    val batteryPct: Int = 0,
    val batteryV: Double = 0.0,
    val gpsFix: Boolean = false,
    val sats: Int = 0,
) {
    companion object {
        fun fromMap(map: Map<*, *>?): CollarStatus {
            if (map == null) return CollarStatus()
            return CollarStatus(
                batteryPct = (map["battery_pct"] as? Number)?.toInt() ?: 0,
                batteryV = (map["battery_v"] as? Number)?.toDouble() ?: 0.0,
                gpsFix = map["gps_fix"] as? Boolean ?: false,
                sats = (map["sats"] as? Number)?.toInt() ?: 0,
            )
        }
    }
}
