package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "device_certs")
@Serializable
data class DeviceCertEntity(
    @PrimaryKey val deviceUuid: String,
    val alias: String,
    val subjectCn: String,
    val fingerprintSha256: String,
    val notBefore: Long,
    val notAfter: Long,
    val keyAlgorithm: String = "RSA",
    val keySize: Int = 2048,
    val serialNumber: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isCurrent: Boolean = true
)
