package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.SettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1")
    fun getSettings(): Flow<SettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateSettings(settings: SettingsEntity)

    @Query("UPDATE settings SET lastPartnerSeen = :timestamp WHERE id = 1")
    suspend fun updateLastSeen(timestamp: Long)

    @Query("UPDATE settings SET lastSyncTimestamp = :timestamp WHERE id = 1")
    suspend fun updateLastSync(timestamp: Long)

    @Query("SELECT * FROM settings WHERE id = 1")
    suspend fun getSettingsSync(): SettingsEntity?

    @Query("UPDATE settings SET myCertFingerprint = :fingerprint, lastCertRotation = :timestamp WHERE id = 1")
    suspend fun updateMyCert(fingerprint: String, timestamp: Long)

    @Query("UPDATE settings SET partnerCertFingerprint = :fingerprint WHERE id = 1")
    suspend fun updatePartnerCert(fingerprint: String)

    @Query("UPDATE settings SET vpnLastConnectedAt = :timestamp WHERE id = 1")
    suspend fun updateVpnConnectedAt(timestamp: Long)

    @Query("UPDATE settings SET vpnAutoConnect = :enabled WHERE id = 1")
    suspend fun setVpnAutoConnect(enabled: Boolean)

    @Query("UPDATE settings SET linkUsedAt = :timestamp WHERE id = 1")
    suspend fun markLinkUsed(timestamp: Long)

    @Query("UPDATE settings SET linkCode = '', linkUsedAt = 0, linkGeneratedAt = 0 WHERE id = 1")
    suspend fun resetLinkTracking()
}
