package com.example.lovyn.data.local.dao

import androidx.room.*
import com.example.lovyn.data.local.entity.DeliveryReceiptEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DeliveryReceiptDao {
    @Query("SELECT * FROM delivery_receipts WHERE messageId = :messageId ORDER BY timestamp ASC")
    fun getReceiptsForMessage(messageId: String): Flow<List<DeliveryReceiptEntity>>

    @Query("SELECT * FROM delivery_receipts WHERE messageId = :messageId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestReceipt(messageId: String): DeliveryReceiptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceipt(receipt: DeliveryReceiptEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceipts(receipts: List<DeliveryReceiptEntity>)

    @Query("DELETE FROM delivery_receipts WHERE messageId = :messageId")
    suspend fun deleteReceiptsForMessage(messageId: String)
}
