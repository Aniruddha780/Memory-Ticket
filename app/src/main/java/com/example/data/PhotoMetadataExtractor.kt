package com.example.data

import android.content.Context
import android.location.Geocoder
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

data class PhotoExifMetadata(
    val dateText: String? = null,
    val timeText: String? = null,
    val locationHint: String? = null
)

class PhotoMetadataExtractor(private val context: Context) {

    suspend fun extract(uri: Uri): PhotoExifMetadata = withContext(Dispatchers.IO) {
        var rawDateString: String? = null
        var latLng: FloatArray? = null

        runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                rawDateString = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME_DIGITIZED)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                val coords = FloatArray(2)
                latLng = if (exif.getLatLong(coords)) coords else null
            } ?: return@withContext PhotoExifMetadata()
        }.getOrElse {
            return@withContext PhotoExifMetadata()
        }

        val parsedDate = parseExifDate(rawDateString)
        val dateText = parsedDate?.let { SimpleDateFormat("MMM dd, yyyy", Locale.US).format(it) }
        val timeText = parsedDate?.let { SimpleDateFormat("hh:mm a", Locale.US).format(it) }

        val locationHint = latLng?.let { coords ->
            reverseGeocode(coords[0].toDouble(), coords[1].toDouble())
        }

        PhotoExifMetadata(
            dateText = dateText,
            timeText = timeText,
            locationHint = locationHint
        )
    }

    private fun parseExifDate(raw: String?): Date? {
        if (raw.isNullOrBlank()) return null
        val patterns = listOf(
            "yyyy:MM:dd HH:mm:ss",
            "yyyy:MM:dd HH:mm",
            "yyyy-MM-dd HH:mm:ss"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).parse(raw.trim())
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    @Suppress("DEPRECATION")
    private suspend fun reverseGeocode(lat: Double, lng: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return runCatching {
            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lng, 1) { list ->
                        if (cont.isActive) cont.resume(list)
                    }
                }
            } else {
                geocoder.getFromLocation(lat, lng, 1)
            }
            val addr = addresses?.firstOrNull() ?: return@runCatching null
            val parts = listOfNotNull(
                addr.featureName?.takeIf { it.isNotBlank() && !it.all { ch -> ch.isDigit() || ch == '-' } && it != addr.locality },
                addr.locality ?: addr.subAdminArea,
                addr.adminArea?.takeIf { it != addr.locality },
                addr.countryName
            ).distinct()
            when {
                parts.size >= 2 -> "${parts[0]}, ${parts[1]}"
                parts.size == 1 -> parts[0]
                else -> null
            }
        }.getOrNull()
    }
}
