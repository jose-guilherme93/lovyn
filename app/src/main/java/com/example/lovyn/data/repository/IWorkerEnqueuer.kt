package com.example.lovyn.data.repository

import com.example.lovyn.data.model.Message

interface IWorkerEnqueuer {
    fun enqueueMessageSend(message: Message)
}
