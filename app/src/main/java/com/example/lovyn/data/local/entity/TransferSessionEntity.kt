package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transfer_sessions")
data class TransferSessionEntity(
    @PrimaryKey val id: String,
    val messageId: String,
    val fileId: String,
    val totalSize: Long,
    val chunkSize: Int = 262144, // 256 KB
    val bytesTransferred: Long = 0,
    val lastVerifiedChunk: Int = -1,
    val checksum: String, // SHA-256 of the complete file
    val chunkChecksums: String, // JSON array of per-chunk SHA-256 hex strings
    val state: String = "IN_PROGRESS", // "IN_PROGRESS", "PAUSED", "COMPLETED", "FAILED"
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
