package com.example.lovyn.worker

import android.content.Context
import androidx.work.*
import com.example.lovyn.data.model.Message
import com.example.lovyn.data.repository.IWorkerEnqueuer

class WorkerEnqueuerImpl(private val context: Context) : IWorkerEnqueuer {
    override fun enqueueMessageSend(message: Message) {
        val data = Data.Builder()
            .putString("message_id", message.id)
            .build()

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<MessageSenderWorker>()
            .setInputData(data)
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30,
                java.util.concurrent.TimeUnit.SECONDS
            )
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "send_message_${message.id}",
            ExistingWorkPolicy.REPLACE,
            workRequest
        )
    }
}
