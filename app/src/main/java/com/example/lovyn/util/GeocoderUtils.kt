package com.example.lovyn.util

import android.content.Context
import android.location.Address
import android.location.Geocoder
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

object GeocoderUtils {

    suspend fun getAddressName(context: Context, latitude: Double, longitude: Double): String = withContext(Dispatchers.IO) {
        // Round to 4 decimal places for caching (~11m precision)
        val latKey = String.format(Locale.US, "%.4f", latitude)
        val lonKey = String.format(Locale.US, "%.4f", longitude)
        val cacheKey = "$latKey,$lonKey"

        val cacheRepo = RepositoryProvider.getGeocodeCacheRepository(context)
        val cached = cacheRepo.getCachedAddress(cacheKey)
        
        if (cached != null) {
            // Check if cache is fresh (e.g., 7 days)
            if (System.currentTimeMillis() - cached.timestamp < 7L * 24 * 60 * 60 * 1000) {
                return@withContext cached.address
            }
        }

        val geocoder = Geocoder(context, Locale.getDefault())
        try {
            val addresses: List<Address>? = geocoder.getFromLocation(latitude, longitude, 1)
            if (!addresses.isNullOrEmpty()) {
                val address = addresses[0]
                
                // Try to get a clean name
                val name = when {
                    !address.featureName.isNullOrBlank() && address.featureName.any { it.isDigit() }.not() -> address.featureName
                    !address.thoroughfare.isNullOrBlank() -> address.thoroughfare
                    !address.subLocality.isNullOrBlank() -> address.subLocality
                    !address.locality.isNullOrBlank() -> address.locality
                    else -> address.getAddressLine(0)?.split(",")?.firstOrNull() ?: "Local Desconhecido"
                }
                
                cacheRepo.insertCache(com.example.lovyn.data.local.entity.GeocodeCacheEntity(cacheKey, name))
                return@withContext name
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return@withContext "Local Desconhecido"
    }
}
