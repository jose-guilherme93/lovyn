package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.lovyn.data.model.CallDirection
import com.example.lovyn.data.model.CallState
import java.util.UUID

@Entity(tableName = "call_log")
data class CallLogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val partnerUuid: String,
    val direction: CallDirection,
    val state: CallState,
    val startedAt: Long,
    val endedAt: Long? = null,
    val durationSeconds: Int? = null,
    val recordingFilePath: String? = null
)
