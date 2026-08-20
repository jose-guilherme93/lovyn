package com.example.lovyn.worker

import android.content.Context
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.example.lovyn.data.model.Message
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.verify
import org.junit.Before
import org.junit.Test

class WorkerEnqueuerImplTest {
    private lateinit var context: Context
    private lateinit var workManager: WorkManager
    private lateinit var workerEnqueuer: WorkerEnqueuerImpl

    @Before
    fun setup() {
        context = mockk(relaxed = true)
        workManager = mockk(relaxed = true)
        mockkStatic(WorkManager::class)
        every { WorkManager.getInstance(context) } returns workManager
        workerEnqueuer = WorkerEnqueuerImpl(context)
    }

    @Test
    fun `enqueueMessageSend enqueues unique work`() {
        val message = Message(id = "test-id", text = "hello")
        
        workerEnqueuer.enqueueMessageSend(message)
        
        verify {
            workManager.enqueueUniqueWork(
                "send_message_test-id",
                any(),
                any<OneTimeWorkRequest>()
            )
        }
    }
}
