package com.pmorales.michi.link.data.remote

import android.os.Build
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.pmorales.michi.link.data.model.CollarModel
import com.pmorales.michi.link.data.repository.CollarRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

class FirestoreRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
) : CollarRepository {
    /**
     * Streams a single collar document from `collars/{deviceId}` in real time,
     * matching `FirestoreDatabaseRepository.getCollarStream` in `michi_link_mobile`.
     */
    override fun getCollarStream(deviceId: String): Flow<CollarModel?> {
        val trimmedId = deviceId.trim()
        if (trimmedId.isEmpty()) return flowOf(null)

        return callbackFlow {
            val registration =
                firestore
                    .collection("collars")
                    .document(trimmedId)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null) {
                            return@addSnapshotListener
                        }
                        if (snapshot != null && snapshot.exists()) {
                            val data = snapshot.data
                            if (data != null) {
                                trySend(CollarModel.fromFirestore(snapshot.id, data))
                            }
                        } else {
                            // Provide a fallback model with the deviceId so the collar still shows in the list
                            trySend(
                                CollarModel(
                                    deviceId = trimmedId,
                                    name = trimmedId,
                                ),
                            )
                        }
                    }

            awaitClose {
                registration.remove()
            }
        }
    }

    /**
     * Streams all registered collars in order, emitting live updates whenever any collar changes in Firestore.
     */
    override fun getCollarsStream(deviceIds: List<String>): Flow<List<CollarModel>> {
        val normalized = deviceIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (normalized.isEmpty()) return flowOf(emptyList())

        val flows = normalized.map { id -> getCollarStream(id) }
        return combine(flows) { models ->
            models.filterNotNull()
        }
    }

    override fun updateWatchDeviceSettings(
        token: String,
        enabledCollars: List<String>,
    ) {
        val trimmedToken = token.trim()
        if (trimmedToken.isEmpty()) return

        val data =
            mapOf(
                "platform" to "WEAR_OS",
                "token" to trimmedToken,
                "lastOpenAt" to FieldValue.serverTimestamp(),
                "enabledCollars" to enabledCollars,
                "wearInfo" to
                    mapOf(
                        "brand" to Build.BRAND,
                        "model" to Build.MODEL,
                        "device" to Build.DEVICE,
                        "sdkInt" to Build.VERSION.SDK_INT,
                    ),
            )

        firestore
            .collection("devices")
            .document(trimmedToken)
            .set(data, SetOptions.merge())
    }
}
