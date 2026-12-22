package com.pmorales.michi.link.data.model

data class CollarRadio(
    val distanceHomeM: Double = 0.0,
    val packetsLostGap: Int = 0,
    val rssi: Int = 0,
    val snr: Double = 0.0,
) {
    companion object {
        fun fromMap(map: Map<*, *>?): CollarRadio {
            if (map == null) return CollarRadio()
            return CollarRadio(
                distanceHomeM = (map["distance_home_m"] as? Number)?.toDouble() ?: 0.0,
                packetsLostGap = (map["packets_lost_gap"] as? Number)?.toInt() ?: 0,
                rssi = (map["rssi"] as? Number)?.toInt() ?: 0,
                snr = (map["snr"] as? Number)?.toDouble() ?: 0.0,
            )
        }
    }
}
