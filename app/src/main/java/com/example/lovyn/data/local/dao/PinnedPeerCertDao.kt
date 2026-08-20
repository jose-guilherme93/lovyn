package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.PinnedPeerCertEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PinnedPeerCertDao {
    @Query("SELECT * FROM pinned_peer_certs WHERE partnerUuid = :partnerUuid LIMIT 1")
    suspend fun getPinnedCert(partnerUuid: String): PinnedPeerCertEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPinnedCert(cert: PinnedPeerCertEntity)

    @Query("DELETE FROM pinned_peer_certs WHERE partnerUuid = :partnerUuid")
    suspend fun removePinnedCert(partnerUuid: String)

    @Query("UPDATE pinned_peer_certs SET isTrusted = :trusted WHERE partnerUuid = :partnerUuid")
    suspend fun setTrustedStatus(partnerUuid: String, trusted: Boolean)

    @Query("UPDATE pinned_peer_certs SET lastVerifiedAt = :timestamp WHERE partnerUuid = :partnerUuid")
    suspend fun updateLastVerified(partnerUuid: String, timestamp: Long)
}
