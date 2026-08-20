package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "geocode_cache")
data class GeocodeCacheEntity(
    @PrimaryKey val latLonKey: String, // format "lat,lon" rounded to some precision
    val address: String,
    val timestamp: Long = System.currentTimeMillis()
)
