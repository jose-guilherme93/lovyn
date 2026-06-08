package com.example.lovyn.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.model.CalendarTask
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.*

class CalendarViewModel(application: Application) : AndroidViewModel(application) {
    private val calendarRepository = RepositoryProvider.getCalendarRepository(application)
    private val settingsDao = DatabaseProvider.getDatabase(application).settingsDao()

    val tasks: StateFlow<List<CalendarTask>> = calendarRepository.getAllTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addTask(title: String, description: String = \"\") {
        viewModelScope.launch {
            val settings = settingsDao.getSettings().firstOrNull()
            val myName = settings?.myName ?: \"Eu\"
            val myPhotoPath = settings?.myProfilePhotoPath

            val newTask = CalendarTask(
                uuid = UUID.randomUUID().toString(),
                title = title,
                description = description,
                creatorName = myName,
                creatorPhotoPath = myPhotoPath
            )
            calendarRepository.addTask(newTask)
        }
    }

    fun toggleTaskCompletion(uuid: String, currentStatus: Boolean) {
        viewModelScope.launch {
            calendarRepository.updateTaskStatus(uuid, !currentStatus)
        }
    }

    fun deleteTask(uuid: String) {
        viewModelScope.launch {
            calendarRepository.deleteTask(uuid)
        }
    }
}
