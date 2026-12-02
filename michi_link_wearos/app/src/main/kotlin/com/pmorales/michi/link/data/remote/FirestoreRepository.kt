package com.pmorales.michi.link.data.remote

import android.app.ActivityManager
import android.content.Context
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
    private val context: Context? = null,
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
        deviceId: String,
        token: String?,
        enabledCollars: List<String>,
        languageCode: String?,
    ) {
        val trimmedId = deviceId.trim()
        if (trimmedId.isEmpty()) return

        val data =
            mutableMapOf<String, Any>(
                "id" to trimmedId,
                "lastOpenAt" to FieldValue.serverTimestamp(),
                "enabledCollars" to enabledCollars,
                "deviceInfo" to buildDeviceInfo(),
            )

        val trimmedToken = token?.trim()
        if (!trimmedToken.isNullOrEmpty()) {
            data["fcmFid"] = trimmedToken
        }

        val trimmedLanguage = languageCode?.trim()
        if (!trimmedLanguage.isNullOrEmpty()) {
            data["language"] = trimmedLanguage
        }

        firestore
            .collection("devices")
            .document(trimmedId)
            .set(data, SetOptions.merge())
    }

    private fun buildDeviceInfo(): Map<String, Any> {
        val info =
            mutableMapOf<String, Any>(
                "id" to Build.ID,
                "platform" to "wearos",
                "versionRelease" to Build.VERSION.RELEASE,
                "osBuild" to Build.VERSION.SDK_INT,
                "securityPatch" to Build.VERSION.SECURITY_PATCH,
                "model" to Build.MODEL,
                "brand" to Build.BRAND,
                "processor" to Build.HARDWARE,
                "cpuCores" to Runtime.getRuntime().availableProcessors(),
                "isPhysicalDevice" to !isEmulator(),
            )

        Build.SUPPORTED_ABIS.firstOrNull()?.let { arch ->
            info["architecture"] = arch
        }

        val activityManager =
            context?.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (activityManager != null) {
            val memInfo = ActivityManager.MemoryInfo()
            activityManager.getMemoryInfo(memInfo)
            info["physicalRamMb"] = (memInfo.totalMem / (1024L * 1024L)).toInt()
            info["availableRamMb"] = (memInfo.availMem / (1024L * 1024L)).toInt()
            info["isLowRamDevice"] = activityManager.isLowRamDevice
        }

        return info
    }

    private fun isEmulator(): Boolean =
        (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic")) ||
            Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.startsWith("unknown") ||
            Build.HARDWARE.contains("goldfish") ||
            Build.HARDWARE.contains("ranchu") ||
            Build.MODEL.contains("google_sdk") ||
            Build.MODEL.contains("Emulator") ||
            Build.MODEL.contains("Android SDK built for x86") ||
            Build.MANUFACTURER.contains("Genymotion") ||
            Build.PRODUCT.contains("sdk_gwear") ||
            Build.PRODUCT.contains("sdk") ||
            Build.PRODUCT.contains("emulator")
}
