package com.example.lovyn.data.repository

import com.example.lovyn.data.local.entity.GeocodeCacheEntity

interface IGeocodeCacheRepository {
    suspend fun getCachedAddress(key: String): GeocodeCacheEntity?
    suspend fun insertCache(cache: GeocodeCacheEntity)
    suspend fun deleteOldCache(expiry: Long)
}
