package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.GeocodeCacheEntity

@Dao
interface GeocodeCacheDao {
    @Query("SELECT * FROM geocode_cache WHERE latLonKey = :key LIMIT 1")
    suspend fun getCachedAddress(key: String): GeocodeCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCache(cache: GeocodeCacheEntity)

    @Query("DELETE FROM geocode_cache WHERE timestamp < :expiry")
    suspend fun deleteOldCache(expiry: Long)
}
