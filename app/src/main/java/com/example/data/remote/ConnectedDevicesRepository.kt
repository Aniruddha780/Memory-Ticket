package com.example.data.remote

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val TAG = "ConnectedDevices"
private const val PREFS_NAME = "tm_security_device"
private const val KEY_DEVICE_ID = "install_device_id"
private const val KEY_LAST_LOCATION = "last_location_text"
private const val KEY_LAST_IP = "last_ip_address"
private const val KEY_TWO_FACTOR = "two_factor_enabled"

@IgnoreExtraProperties
data class ConnectedDeviceSession(
    val userId: String = "",
    val deviceId: String = "",
    val deviceType: String = "",
    val deviceModel: String = "",
    val locationText: String = "",
    val ipAddress: String = "",
    @ServerTimestamp val lastAccessedAt: Timestamp? = null
) {
    fun formattedLastAccessed(): String {
        val millis = lastAccessedAt?.toDate()?.time ?: System.currentTimeMillis()
        return SimpleDateFormat("d MMM yyyy, HH:mm", Locale.ENGLISH).format(Date(millis))
    }
}

object SecurityDevicePrefs {
    fun getOrCreateDeviceId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_ID, null)?.takeIf { it.isNotBlank() }
        if (existing != null) return existing
        val generated = "dev_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        return generated
    }

    fun isTwoFactorEnabled(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_TWO_FACTOR, false)

    fun setTwoFactorEnabled(context: Context, enabled: Boolean) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_TWO_FACTOR, enabled)
            .apply()
    }

    fun getCachedLocation(context: Context): Pair<String, String> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val fallbackCountry = Locale.getDefault().displayCountry.ifBlank { "Unknown location" }
        val loc = prefs.getString(KEY_LAST_LOCATION, null)?.takeIf { it.isNotBlank() } ?: fallbackCountry
        val ip = prefs.getString(KEY_LAST_IP, null)?.takeIf { it.isNotBlank() } ?: "Unavailable"
        return loc to ip
    }

    fun saveCachedLocation(context: Context, locationText: String, ipAddress: String) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_LOCATION, locationText)
            .putString(KEY_LAST_IP, ipAddress)
            .apply()
    }
}

class ConnectedDevicesRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val auth = Firebase.auth
    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
    }

    val currentDeviceId: String
        get() = SecurityDevicePrefs.getOrCreateDeviceId(appContext)

    private fun currentDeviceType(): String {
        val release = Build.VERSION.RELEASE?.trim().orEmpty().ifBlank { Build.VERSION.SDK_INT.toString() }
        return "Android$release".take(40)
    }

    private fun currentDeviceModel(): String {
        val brand = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val combined = when {
            model.startsWith(brand, ignoreCase = true) -> model
            brand.isNotBlank() && model.isNotBlank() -> "$brand $model"
            else -> model.ifBlank { "Android device" }
        }
        return combined.take(80)
    }

    private suspend fun fetchApproxLocationAndIp(): Pair<String, String> = withContext(Dispatchers.IO) {
        val cached = SecurityDevicePrefs.getCachedLocation(appContext)
        var conn: HttpURLConnection? = null
        try {
            val url = URL("https://ipwho.is/?fields=success,ip,region,country")
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 4000
                requestMethod = "GET"
            }
            if (conn.responseCode in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                if (json.optBoolean("success", true)) {
                    val ip = json.optString("ip").trim()
                    val region = json.optString("region").trim()
                    val country = json.optString("country").trim()
                    val location = listOf(region, country).filter { it.isNotBlank() }.joinToString(", ")
                        .ifBlank { cached.first }
                    val safeIp = ip.ifBlank { cached.second }
                    SecurityDevicePrefs.saveCachedLocation(appContext, location, safeIp)
                    return@withContext location to safeIp
                }
            }
        } catch (e: Exception) {
            Log.d(TAG, "IP location lookup skipped/offline: ${e.message}")
        } finally {
            conn?.disconnect()
        }
        cached
    }

    suspend fun buildLocalSessionPreview(): ConnectedDeviceSession {
        val (loc, ip) = fetchApproxLocationAndIp()
        return ConnectedDeviceSession(
            userId = auth.currentUser?.uid.orEmpty(),
            deviceId = currentDeviceId,
            deviceType = currentDeviceType(),
            deviceModel = currentDeviceModel(),
            locationText = loc.take(120),
            ipAddress = ip.take(64),
            lastAccessedAt = Timestamp.now()
        )
    }

    suspend fun recordCurrentSession(): Result<ConnectedDeviceSession> {
        val uid = auth.currentUser?.uid
            ?: return Result.success(buildLocalSessionPreview())
        return try {
            val (loc, ip) = fetchApproxLocationAndIp()
            val deviceId = currentDeviceId
            val deviceType = currentDeviceType()
            val deviceModel = currentDeviceModel()
            val safeLocation = loc.take(120)
            val safeIp = ip.take(64)

            val payload = mapOf(
                "userId" to uid,
                "deviceId" to deviceId,
                "deviceType" to deviceType,
                "deviceModel" to deviceModel,
                "locationText" to safeLocation,
                "ipAddress" to safeIp,
                "lastAccessedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users")
                .document(uid)
                .collection("loginSessions")
                .document(deviceId)
                .set(payload)
                .await()

            Result.success(
                ConnectedDeviceSession(
                    userId = uid,
                    deviceId = deviceId,
                    deviceType = deviceType,
                    deviceModel = deviceModel,
                    locationText = safeLocation,
                    ipAddress = safeIp,
                    lastAccessedAt = Timestamp.now()
                )
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not sync login session: ${e.message}")
            Result.failure(e)
        }
    }

    fun observeSessions(userId: String): Flow<List<ConnectedDeviceSession>> = flow {
        val uid = auth.currentUser?.uid
        if (uid == null || uid != userId) {
            emit(listOf(buildLocalSessionPreview()))
            return@flow
        }
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("loginSessions")
                .orderBy("lastAccessedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        doc.toObject(
                            ConnectedDeviceSession::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }
                }
                .catch { e ->
                    Log.w(TAG, "Error observing login sessions: ${e.message}")
                    emit(listOf(buildLocalSessionPreview()))
                }
        )
    }

    suspend fun revokeSession(deviceId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return runCatching {
            db.collection("users")
                .document(uid)
                .collection("loginSessions")
                .document(deviceId)
                .delete()
                .await()
            Unit
        }
    }
}
