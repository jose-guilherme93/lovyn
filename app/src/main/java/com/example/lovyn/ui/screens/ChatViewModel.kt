package com.example.lovyn.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val chatRepository = RepositoryProvider.getChatRepository(application)
    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages

    init {
        loadMessages("couple_id")
    }

    private fun loadMessages(coupleId: String) {
        viewModelScope.launch {
            chatRepository.getMessages(coupleId).collectLatest {
                _messages.value = it
            }
        }
    }

    fun sendMessage(text: String) {
        viewModelScope.launch {
            val newMessage = Message(senderId = "Eu", text = text)
            chatRepository.sendMessage("couple_id", newMessage)
        }
    }
}
