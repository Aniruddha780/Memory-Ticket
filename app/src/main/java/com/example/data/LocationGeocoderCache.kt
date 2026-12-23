package com.example.data

import android.content.Context
import android.location.Geocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Resolves ticket location strings to latitude/longitude coordinates using a fast built-in
 * city gazetteer fallback paired with Android's on-device Geocoder (no API key required).
 */
object LocationGeocoderCache {

    private val offlineCities: Map<String, Pair<Double, Double>> = mapOf(
        "new york" to (40.7128 to -74.0060),
        "nyc" to (40.7128 to -74.0060),
        "brooklyn" to (40.6782 to -73.9442),
        "los angeles" to (34.0522 to -118.2437),
        "san francisco" to (37.7749 to -122.4194),
        "chicago" to (41.8781 to -87.6298),
        "miami" to (25.7617 to -80.1918),
        "seattle" to (47.6062 to -122.3321),
        "austin" to (30.2672 to -97.7431),
        "boston" to (42.3601 to -71.0589),
        "toronto" to (43.6532 to -79.3832),
        "vancouver" to (49.2827 to -123.1207),
        "montreal" to (45.5017 to -73.5673),
        "mexico city" to (19.4326 to -99.1332),
        "rio" to (-22.9068 to -43.1729),
        "buenos aires" to (-34.6037 to -58.3816),
        "lima" to (-12.0464 to -77.0428),
        "london" to (51.5072 to -0.1276),
        "paris" to (48.8566 to 2.3522),
        "lisbon" to (38.7223 to -9.1393),
        "madrid" to (40.4168 to -3.7038),
        "barcelona" to (41.3874 to 2.1686),
        "rome" to (41.9028 to 12.4964),
        "florence" to (43.7696 to 11.2558),
        "flr" to (43.7696 to 11.2558),
        "amalfi" to (40.6340 to 14.6027),
        "naples" to (40.8518 to 14.2681),
        "nap" to (40.8518 to 14.2681),
        "venice" to (45.4408 to 12.3155),
        "milan" to (45.4642 to 9.1900),
        "genoa" to (44.4056 to 8.9463),
        "cinque" to (44.1461 to 9.6439),
        "amsterdam" to (52.3676 to 4.9041),
        "berlin" to (52.5200 to 13.4050),
        "munich" to (48.1351 to 11.5820),
        "prague" to (50.0755 to 14.4378),
        "vienna" to (48.2082 to 16.3738),
        "zurich" to (47.3769 to 8.5417),
        "bern" to (46.9480 to 7.4474),
        "athens" to (37.9838 to 23.7275),
        "santorini" to (36.3932 to 25.4615),
        "dublin" to (53.3498 to -6.2603),
        "edinburgh" to (55.9533 to -3.1883),
        "reykjavik" to (64.1466 to -21.9426),
        "istanbul" to (41.0082 to 28.9784),
        "cairo" to (30.0444 to 31.2357),
        "marrakech" to (31.6295 to -7.9811),
        "cape town" to (-33.9249 to 18.4241),
        "nairobi" to (-1.2921 to 36.8219),
        "dubai" to (25.2048 to 55.2708),
        "mumbai" to (19.0760 to 72.8777),
        "delhi" to (28.7041 to 77.1025),
        "bangalore" to (12.9716 to 77.5946),
        "bengaluru" to (12.9716 to 77.5946),
        "kolkata" to (22.5726 to 88.3639),
        "jaipur" to (26.9124 to 75.7873),
        "goa" to (15.2993 to 74.1240),
        "bangkok" to (13.7563 to 100.5018),
        "singapore" to (1.3521 to 103.8198),
        "bali" to (-8.4095 to 115.1889),
        "hong kong" to (22.3193 to 114.1694),
        "taipei" to (25.0330 to 121.5654),
        "seoul" to (37.5665 to 126.9780),
        "tokyo" to (35.6762 to 139.6503),
        "kyoto" to (35.0116 to 135.7681),
        "osaka" to (34.6937 to 135.5023),
        "sydney" to (-33.8688 to 151.2093),
        "melbourne" to (-37.8136 to 144.9631),
        "auckland" to (-36.8509 to 174.7645),
        "sierra" to (37.8651 to -119.5383),
        "harbor" to (40.7061 to -74.0092),
        "riverside" to (33.9806 to -117.3755),
        "downtown" to (34.0522 to -118.2437)
    )

    fun matchOfflineCity(locationText: String): Pair<Double, Double>? {
        val lower = locationText.lowercase(Locale.US).trim()
        if (lower.isBlank()) return null
        return offlineCities.entries.firstOrNull { (city, _) ->
            lower.contains(city)
        }?.value
    }

    @Suppress("DEPRECATION")
    suspend fun resolve(context: Context, rawLocation: String): Pair<Double, Double>? =
        withContext(Dispatchers.IO) {
            val cleaned = rawLocation.trim()
            if (cleaned.isBlank()) return@withContext null

            // Check offline gazetteer first for snappy instant plotting
            matchOfflineCity(cleaned)?.let { return@withContext it }

            // Strip route arrows like "NAP → FLR" and retry destination part
            val splitParts = cleaned.split("→", "->", "·", "•", ",").map { it.trim() }.filter { it.length >= 2 }
            for (part in splitParts) {
                matchOfflineCity(part)?.let { return@withContext it }
            }

            if (!Geocoder.isPresent()) return@withContext null
            runCatching {
                val geocoder = Geocoder(context.applicationContext, Locale.getDefault())
                val query = splitParts.lastOrNull() ?: cleaned
                val results = geocoder.getFromLocationName(query, 1)
                val first = results?.firstOrNull() ?: return@runCatching null
                first.latitude to first.longitude
            }.getOrNull()
        }
}
