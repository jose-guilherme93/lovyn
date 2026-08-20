package com.example.lovyn.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.model.CalendarTask
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.*

class CalendarViewModel(application: Application) : AndroidViewModel(application) {
    private val calendarRepository = RepositoryProvider.getCalendarRepository(application)
    private val settingsRepository = RepositoryProvider.getSettingsRepository(application)

    private val _selectedDate = MutableStateFlow(Calendar.getInstance())
    val selectedDate: StateFlow<Calendar> = _selectedDate

    val myName: StateFlow<String> = settingsRepository.getGlobalSettings()
        .map { it.myName.ifBlank { "Eu" } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Eu")

    val tasks: StateFlow<List<CalendarTask>> = calendarRepository.getAllTasks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val partnerName: StateFlow<String> = settingsRepository.getGlobalSettings()
        .map { it.partnerName.ifBlank { "Parceiro" } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Parceiro")

    fun selectDate(date: Calendar) {
        _selectedDate.value = date
    }

    fun addTask(title: String, description: String = "", date: Calendar, assignedTo: String? = null, mediaPath: String? = null, linkUrl: String? = null) {
        viewModelScope.launch {
            val settings = settingsRepository.getGlobalSettings().firstOrNull()
            val myName = settings?.myName ?: "Eu"
            val myPhotoPath = settings?.myProfilePhotoPath

            val newTask = CalendarTask(
                uuid = UUID.randomUUID().toString(),
                title = title,
                description = description,
                creatorName = myName,
                creatorPhotoPath = myPhotoPath,
                dueDate = date.timeInMillis,
                assignedTo = assignedTo,
                mediaPath = mediaPath,
                linkUrl = linkUrl
            )
            calendarRepository.addTask(newTask)
        }
    }

    fun updateTask(uuid: String, title: String, description: String, date: Calendar, assignedTo: String? = null, mediaPath: String? = null, linkUrl: String? = null) {
        viewModelScope.launch {
            val existing = tasks.value.find { it.uuid == uuid } ?: return@launch
            val updated = existing.copy(
                title = title,
                description = description,
                dueDate = date.timeInMillis,
                assignedTo = assignedTo,
                mediaPath = mediaPath,
                linkUrl = linkUrl
            )
            calendarRepository.updateTask(updated)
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
