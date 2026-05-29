package com.example.lovyn.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class ReplyReceiver : BroadcastReceiver() {
    companion object {
        const val KEY_TEXT_REPLY = "key_text_reply"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val remoteInput = RemoteInput.getResultsFromIntent(intent)
        if (remoteInput != null) {
            val replyText = remoteInput.getCharSequence(KEY_TEXT_REPLY).toString()
            
            CoroutineScope(Dispatchers.IO).launch {
                val settingsDao = DatabaseProvider.getDatabase(context).settingsDao()
                val settings = settingsDao.getSettings().firstOrNull()
                val myName = settings?.myName ?: "Eu"
                
                val chatRepository = RepositoryProvider.getChatRepository(context)
                val newMessage = Message(senderId = myName, text = replyText)
                
                chatRepository.sendMessage("couple_id", newMessage)
                
                // Atualizar a notificação para mostrar que foi enviada ou remover
                val notificationHelper = NotificationHelper(context)
                notificationHelper.cancelAll()
            }
        }
    }
}
