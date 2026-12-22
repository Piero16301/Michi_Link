package com.pmorales.michi.link.data.model

data class CollarConfig(
    val maxDistanceM: Int = 0,
    val minBatteryPct: Int = 0,
    val requireGpsFix: Boolean = false,
    val notifLanguage: String = "es",
) {
    companion object {
        fun fromMap(map: Map<*, *>?): CollarConfig {
            if (map == null) return CollarConfig()
            return CollarConfig(
                maxDistanceM = (map["max_distance_m"] as? Number)?.toInt() ?: 0,
                minBatteryPct = (map["min_battery_pct"] as? Number)?.toInt() ?: 0,
                requireGpsFix = map["require_gps_fix"] as? Boolean ?: false,
                notifLanguage = map["notif_language"] as? String ?: "es",
            )
        }
    }
}
