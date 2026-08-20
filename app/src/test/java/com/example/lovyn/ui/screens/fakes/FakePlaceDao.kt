package com.example.lovyn.ui.screens.fakes

import com.example.lovyn.data.local.dao.PlaceDao
import com.example.lovyn.data.local.entity.PlaceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class FakePlaceDao : PlaceDao {

    private val _places = MutableStateFlow<List<PlaceEntity>>(emptyList())

    override fun getAllPlaces(): Flow<List<PlaceEntity>> = _places

    override suspend fun getAllPlacesSync(): List<PlaceEntity> = _places.value

    override suspend fun insertPlace(place: PlaceEntity) {
        val id = if (place.id == 0L) (_places.value.maxOfOrNull { it.id } ?: 0) + 1 else place.id
        _places.value = _places.value.filter { it.id != id } + place.copy(id = id)
    }

    override suspend fun deletePlace(place: PlaceEntity) {
        _places.value = _places.value.filter { it.id != place.id }
    }

    override suspend fun deletePlaceById(id: Long) {
        _places.value = _places.value.filter { it.id != id }
    }

    fun reset() {
        _places.value = emptyList()
    }

    val places: List<PlaceEntity> get() = _places.value
}
