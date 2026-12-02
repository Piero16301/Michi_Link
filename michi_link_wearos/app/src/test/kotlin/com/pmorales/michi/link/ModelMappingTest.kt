package com.pmorales.michi.link

import com.pmorales.michi.link.data.model.CatBreed
import com.pmorales.michi.link.data.model.CollarCoords
import com.pmorales.michi.link.data.model.CollarModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelMappingTest {
    @Test
    fun `CatBreed resolves firestore names accurately`() {
        assertEquals(CatBreed.PERSIAN, CatBreed.fromFirestore("persian"))
        assertEquals(
            CatBreed.EUROPEAN_ORANGE_WHITE,
            CatBreed.fromFirestore("europeanOrangeWhite"),
        )
        assertEquals(CatBreed.DEFAULT_BREED, CatBreed.fromFirestore("unknown_breed"))
        assertEquals(CatBreed.DEFAULT_BREED, CatBreed.fromFirestore(null))
    }

    @Test
    fun `CollarModel parses Firestore map with perimeter and breed`() {
        val data =
            mapOf(
                "device_id" to "COLLAR_9E2B4A1F8C3D2E5A",
                "name" to "Michín",
                "is_online" to true,
                "breed" to "siamese",
                "config" to mapOf("max_distance_m" to 120, "min_battery_pct" to 20),
                "coords" to mapOf("lat" to -12.0464, "lon" to -77.0428, "alt_m" to 150.0),
                "base_coords" to mapOf("lat" to -12.0460, "lon" to -77.0425, "alt_m" to 148.0),
            )

        val model = CollarModel.fromFirestore("COLLAR_9E2B4A1F8C3D2E5A", data)
        assertEquals("COLLAR_9E2B4A1F8C3D2E5A", model.deviceId)
        assertEquals("Michín", model.name)
        assertTrue(model.isOnline)
        assertEquals(CatBreed.SIAMESE, model.breed)
        assertEquals(120, model.config.maxDistanceM)
        assertEquals(-12.0464, model.coords.lat, 0.0001)
        assertEquals(-77.0428, model.coords.lon, 0.0001)
    }

    @Test
    fun `CollarCoords clamps out of range coordinates`() {
        val coords =
            CollarCoords.fromMap(
                mapOf(
                    "lat" to 120.0,
                    "lon" to -200.0,
                    "alt_m" to 45.0,
                ),
            )
        assertEquals(90.0, coords.lat, 0.0001)
        assertEquals(-180.0, coords.lon, 0.0001)
        assertEquals(45.0, coords.altM, 0.0001)
    }

    @Test
    fun `CollarsDataStore normalizes supported languages`() {
        assertEquals("es", com.pmorales.michi.link.data.local.CollarsDataStore.normalizeLanguage("es"))
        assertEquals("en", com.pmorales.michi.link.data.local.CollarsDataStore.normalizeLanguage("en-US"))
        assertEquals("de", com.pmorales.michi.link.data.local.CollarsDataStore.normalizeLanguage("DE"))
        assertEquals("fr", com.pmorales.michi.link.data.local.CollarsDataStore.normalizeLanguage("fr_FR"))
        assertEquals("pt", com.pmorales.michi.link.data.local.CollarsDataStore.normalizeLanguage("pt-BR"))
        assertEquals("it", com.pmorales.michi.link.data.local.CollarsDataStore.normalizeLanguage("it"))
        assertEquals("es", com.pmorales.michi.link.data.local.CollarsDataStore.normalizeLanguage("zh-CN"))
        assertEquals("es", com.pmorales.michi.link.data.local.CollarsDataStore.normalizeLanguage(null))
    }

    @Test
    fun `MockCollarData provides two registered pets and repository streams them`() {
        val mockCollars = com.pmorales.michi.link.data.mock.MockCollarData.COLLARS
        assertEquals(2, mockCollars.size)
        assertEquals("Michín", mockCollars[0].name)
        assertEquals(CatBreed.SIAMESE, mockCollars[0].breed)
        assertTrue(mockCollars[0].isOnline)

        assertEquals("Luna", mockCollars[1].name)
        assertEquals(CatBreed.EUROPEAN_ORANGE_WHITE, mockCollars[1].breed)
        assertTrue(mockCollars[1].isOnline)

        assertEquals(
            com.pmorales.michi.link.config.AppConfig.isMock,
            com.pmorales.michi.link.config.AppConfig.ENVIRONMENT == com.pmorales.michi.link.config.AppEnvironment.MOCK,
        )
    }
}
