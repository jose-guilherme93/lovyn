package com.example.lovyn.data.repository

import com.example.lovyn.data.local.dao.GeocodeCacheDao
import com.example.lovyn.data.local.entity.GeocodeCacheEntity

class GeocodeCacheRepositoryImpl(private val geocodeCacheDao: GeocodeCacheDao) : IGeocodeCacheRepository {
    override suspend fun getCachedAddress(key: String): GeocodeCacheEntity? {
        return geocodeCacheDao.getCachedAddress(key)
    }

    override suspend fun insertCache(cache: GeocodeCacheEntity) {
        geocodeCacheDao.insertCache(cache)
    }

    override suspend fun deleteOldCache(expiry: Long) {
        geocodeCacheDao.deleteOldCache(expiry)
    }
}
