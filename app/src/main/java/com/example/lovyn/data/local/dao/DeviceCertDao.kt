package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.DeviceCertEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceCertDao {
    @Query("SELECT * FROM device_certs WHERE isCurrent = 1 LIMIT 1")
    suspend fun getCurrentCert(): DeviceCertEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCert(cert: DeviceCertEntity)

    @Query("UPDATE device_certs SET isCurrent = 0")
    suspend fun clearCurrentStatus()
}
