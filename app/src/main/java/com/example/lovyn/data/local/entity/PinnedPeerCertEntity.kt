package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "pinned_peer_certs")
@Serializable
data class PinnedPeerCertEntity(
    @PrimaryKey val partnerUuid: String,
    val fingerprintSha256: String,
    val pemBody: String,
    val subjectCn: String,
    val pairedAt: Long = System.currentTimeMillis(),
    val lastVerifiedAt: Long? = null,
    val isTrusted: Boolean = true
)
