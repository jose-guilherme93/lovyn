package com.example.lovyn.data.repository

import android.content.Context
import com.example.lovyn.data.local.DatabaseProvider

object RepositoryProvider {
    private var userRepo: IUserRepository? = null
    private var chatRepo: IChatRepository? = null

    fun getUserRepository(context: Context): IUserRepository {
        return userRepo ?: synchronized(this) {
            val db = DatabaseProvider.getDatabase(context)
            val repo = LocalUserRepository(db.statusLogDao())
            userRepo = repo
            repo
        }
    }

    fun getChatRepository(context: Context): IChatRepository {
        return chatRepo ?: synchronized(this) {
            val db = DatabaseProvider.getDatabase(context)
            val repo = LocalChatRepository(db.messageDao(), db.settingsDao(), context.applicationContext)
            chatRepo = repo
            repo
        }
    }
}
