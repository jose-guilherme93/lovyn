package com.example.lovyn.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "story_facts")
@Serializable
data class StoryFactEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val date: Long, // Timestamp
    val authorUuid: String,
    val type: String = "EVENT", // EVENT, TRIP, ANNIVERSARY, etc.
    val remoteId: String? = null,
    val isSynced: Boolean = false
)
