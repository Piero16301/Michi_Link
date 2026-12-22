package com.pmorales.michi.link.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "michi_link_wear_prefs",
)

data class StoredCollarsState(
    val collars: List<String> = emptyList(),
    val selectedCollarId: String? = null,
    val languageCode: String = CollarsDataStore.DEFAULT_LANGUAGE,
)

class CollarsDataStore(
    private val context: Context,
) {
    companion object {
        val SUPPORTED_LANGUAGES = setOf("es", "en", "de", "fr", "pt", "it")
        const val DEFAULT_LANGUAGE = "es"

        fun normalizeLanguage(code: String?): String {
            val trimmed = code?.trim()?.lowercase().orEmpty()
            val baseCode =
                if (trimmed.contains("-") || trimmed.contains("_")) {
                    trimmed.split('-', '_').first()
                } else {
                    trimmed
                }
            return if (SUPPORTED_LANGUAGES.contains(baseCode)) baseCode else DEFAULT_LANGUAGE
        }
    }

    private object Keys {
        val COLLARS_CSV = stringPreferencesKey("collars_csv")
        val SELECTED_COLLAR_ID = stringPreferencesKey("selected_collar_id")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val DEVICE_ID = stringPreferencesKey("device_id")
    }

    val stateFlow: Flow<StoredCollarsState> =
        context.dataStore.data.map { prefs ->
            val collars = parseCollars(prefs[Keys.COLLARS_CSV])
            val rawSelected = prefs[Keys.SELECTED_COLLAR_ID]?.takeIf { it.isNotBlank() }
            val resolvedSelected =
                when {
                    rawSelected != null && collars.contains(rawSelected) -> rawSelected
                    collars.isNotEmpty() -> collars.first()
                    else -> null
                }
            val lang = normalizeLanguage(prefs[Keys.LANGUAGE_CODE])
            StoredCollarsState(
                collars = collars,
                selectedCollarId = resolvedSelected,
                languageCode = lang,
            )
        }

    val collarsFlow: Flow<List<String>> = stateFlow.map { it.collars }

    val selectedCollarIdFlow: Flow<String?> = stateFlow.map { it.selectedCollarId }

    val languageCodeFlow: Flow<String> = stateFlow.map { it.languageCode }

    suspend fun getSnapshot(): StoredCollarsState = stateFlow.first()

    suspend fun getOrCreateDeviceId(): String {
        val existing = context.dataStore.data.first()[Keys.DEVICE_ID]?.trim()
        if (!existing.isNullOrEmpty()) {
            return existing
        }
        val newId = UUID.randomUUID().toString()
        context.dataStore.edit { prefs ->
            prefs[Keys.DEVICE_ID] = newId
        }
        return newId
    }

    /**
     * Updates the full list of collars synced from the mobile app and returns the diff
     * (`added` and `removed` collar IDs) so the watch can subscribe/unsubscribe FCM topics.
     */
    suspend fun updateSyncedCollars(
        newCollars: List<String>,
        preferredSelectedId: String? = null,
        languageCode: String? = null,
    ): CollarSyncDiff {
        val normalizedNew = newCollars.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        var added = emptyList<String>()
        var removed = emptyList<String>()

        context.dataStore.edit { prefs ->
            val previous = parseCollars(prefs[Keys.COLLARS_CSV])
            val prevSet = previous.toSet()
            val newSet = normalizedNew.toSet()

            added = normalizedNew.filter { it !in prevSet }
            removed = previous.filter { it !in newSet }

            prefs[Keys.COLLARS_CSV] = normalizedNew.joinToString(",")

            val currentSelected = prefs[Keys.SELECTED_COLLAR_ID]?.takeIf { it.isNotBlank() }
            val nextSelected =
                when {
                    !preferredSelectedId.isNullOrBlank() &&
                        normalizedNew.contains(preferredSelectedId.trim()) ->
                        preferredSelectedId.trim()
                    currentSelected != null && normalizedNew.contains(currentSelected) ->
                        currentSelected
                    normalizedNew.isNotEmpty() -> normalizedNew.first()
                    else -> ""
                }
            prefs[Keys.SELECTED_COLLAR_ID] = nextSelected

            if (!languageCode.isNullOrBlank()) {
                prefs[Keys.LANGUAGE_CODE] = normalizeLanguage(languageCode)
            }
        }

        return CollarSyncDiff(
            added = added,
            removed = removed,
            currentCollars = normalizedNew,
        )
    }

    suspend fun saveLanguage(languageCode: String?) {
        val normalized = normalizeLanguage(languageCode)
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE_CODE] = normalized
        }
    }

    suspend fun addCollar(deviceId: String): Boolean {
        val trimmed = deviceId.trim()
        if (trimmed.isEmpty()) return false
        var wasAdded = false

        context.dataStore.edit { prefs ->
            val current = parseCollars(prefs[Keys.COLLARS_CSV])
            if (!current.contains(trimmed)) {
                wasAdded = true
                val updated = current + trimmed
                prefs[Keys.COLLARS_CSV] = updated.joinToString(",")
                val currentSelected = prefs[Keys.SELECTED_COLLAR_ID]?.takeIf { it.isNotBlank() }
                if (currentSelected == null) {
                    prefs[Keys.SELECTED_COLLAR_ID] = trimmed
                }
            }
        }
        return wasAdded
    }

    suspend fun removeCollar(deviceId: String): Boolean {
        val trimmed = deviceId.trim()
        if (trimmed.isEmpty()) return false
        var wasRemoved = false

        context.dataStore.edit { prefs ->
            val current = parseCollars(prefs[Keys.COLLARS_CSV])
            if (current.contains(trimmed)) {
                wasRemoved = true
                val updated = current.filter { it != trimmed }
                prefs[Keys.COLLARS_CSV] = updated.joinToString(",")
                val currentSelected = prefs[Keys.SELECTED_COLLAR_ID]?.takeIf { it.isNotBlank() }
                if (currentSelected == trimmed) {
                    prefs[Keys.SELECTED_COLLAR_ID] = updated.firstOrNull().orEmpty()
                }
            }
        }
        return wasRemoved
    }

    suspend fun selectCollar(deviceId: String?) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_COLLAR_ID] = deviceId?.trim().orEmpty()
        }
    }

    private fun parseCollars(csv: String?): List<String> {
        if (csv.isNullOrBlank()) return emptyList()
        return csv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
}

data class CollarSyncDiff(
    val added: List<String>,
    val removed: List<String>,
    val currentCollars: List<String>,
)
