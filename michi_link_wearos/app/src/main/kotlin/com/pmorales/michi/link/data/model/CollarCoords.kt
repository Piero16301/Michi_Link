package com.pmorales.michi.link.data.model

data class CollarCoords(
    val altM: Double = 0.0,
    val lat: Double = 0.0,
    val lon: Double = 0.0,
) {
    val isValid: Boolean
        get() = lat != 0.0 || lon != 0.0

    companion object {
        fun fromMap(map: Map<*, *>?): CollarCoords {
            if (map == null) return CollarCoords()
            val rawLat = (map["lat"] as? Number)?.toDouble() ?: 0.0
            val rawLon = (map["lon"] as? Number)?.toDouble() ?: 0.0
            val rawAlt = (map["alt_m"] as? Number)?.toDouble() ?: 0.0

            val lat = if (rawLat.isFinite()) rawLat.coerceIn(-90.0, 90.0) else 0.0
            val lon = if (rawLon.isFinite()) rawLon.coerceIn(-180.0, 180.0) else 0.0
            val altM = if (rawAlt.isFinite()) rawAlt else 0.0
            return CollarCoords(altM = altM, lat = lat, lon = lon)
        }
    }
}
