package com.pmorales.michi.link.data.mock

import com.pmorales.michi.link.data.model.CatBreed
import com.pmorales.michi.link.data.model.CollarConfig
import com.pmorales.michi.link.data.model.CollarCoords
import com.pmorales.michi.link.data.model.CollarModel
import com.pmorales.michi.link.data.model.CollarRadio
import com.pmorales.michi.link.data.model.CollarStatus
import java.util.Date

/**
 * Datos estáticos de prueba (Mock) con dos mascotas registradas:
 * 1. "Michín": Gato Siamés con estación base y perímetro seguro de 120m.
 * 2. "Luna": Gata común europea (Orange & White) con estación base y perímetro seguro de 90m.
 */
object MockCollarData {
    val MICHIN =
        CollarModel(
            deviceId = "COLLAR_MOCK_MICHIN",
            name = "Michín",
            isOnline = true,
            hasActiveAlert = false,
            breed = CatBreed.SIAMESE,
            coords = CollarCoords(lat = -12.046374, lon = -77.042793, altM = 150.0),
            baseCoords = CollarCoords(lat = -12.045850, lon = -77.042250, altM = 148.0),
            config =
                CollarConfig(
                    maxDistanceM = 120,
                    minBatteryPct = 20,
                    requireGpsFix = true,
                    notifLanguage = "es",
                ),
            radio =
                CollarRadio(
                    distanceHomeM = 58.0,
                    rssi = -68,
                    snr = 9.2,
                ),
            status =
                CollarStatus(
                    batteryPct = 85,
                    batteryV = 4.12,
                    gpsFix = true,
                    sats = 9,
                ),
            lastSeen = Date(),
        )

    val LUNA =
        CollarModel(
            deviceId = "COLLAR_MOCK_LUNA",
            name = "Luna",
            isOnline = true,
            hasActiveAlert = false,
            breed = CatBreed.EUROPEAN_ORANGE_WHITE,
            coords = CollarCoords(lat = -12.047120, lon = -77.043510, altM = 152.0),
            baseCoords = CollarCoords(lat = -12.046800, lon = -77.043100, altM = 150.0),
            config =
                CollarConfig(
                    maxDistanceM = 90,
                    minBatteryPct = 15,
                    requireGpsFix = true,
                    notifLanguage = "es",
                ),
            radio =
                CollarRadio(
                    distanceHomeM = 36.0,
                    rssi = -74,
                    snr = 7.8,
                ),
            status =
                CollarStatus(
                    batteryPct = 72,
                    batteryV = 3.98,
                    gpsFix = true,
                    sats = 8,
                ),
            lastSeen = Date(),
        )

    val COLLARS: List<CollarModel> = listOf(MICHIN, LUNA)

    val DEVICE_IDS: List<String> = COLLARS.map { it.deviceId }
}
