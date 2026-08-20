package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "delivery_receipts")
data class DeliveryReceiptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: String,
    val status: String,
    val timestamp: Long = System.currentTimeMillis(),
    val details: String? = null
)
