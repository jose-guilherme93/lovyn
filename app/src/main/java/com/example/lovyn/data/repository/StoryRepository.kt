package com.example.lovyn.data.repository

import android.content.Context
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.StoryFactEntity
import kotlinx.coroutines.flow.Flow

class StoryRepository(private val context: Context) {
    private val storyFactDao = DatabaseProvider.getDatabase(context).storyFactDao()
    private val settingsDao = DatabaseProvider.getDatabase(context).settingsDao()

    fun getAllFacts(): Flow<List<StoryFactEntity>> = storyFactDao.getAllFacts()

    suspend fun addFact(title: String, description: String, date: Long, type: String = "EVENT") {
        val settings = settingsDao.getSettingsSync()
        val fact = StoryFactEntity(
            title = title,
            description = description,
            date = date,
            authorUuid = settings?.myUuid ?: "",
            type = type
        )
        storyFactDao.insertFact(fact)
        // Trigger sync here if needed
    }

    suspend fun deleteFact(fact: StoryFactEntity) {
        storyFactDao.deleteFact(fact)
    }
}
