package com.example.lovyn.data.repository

import android.content.Context
import com.example.lovyn.data.local.dao.SettingsDao
import com.example.lovyn.data.local.dao.StatusLogDao
import com.example.lovyn.data.local.entity.StatusLogEntity
import com.example.lovyn.data.model.UserStatus
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

class LocalUserRepositoryTest {
    private lateinit var statusLogDao: StatusLogDao
    private lateinit var settingsDao: SettingsDao
    private lateinit var context: Context
    private lateinit var widgetUpdater: IWidgetUpdater
    private lateinit var repository: LocalUserRepository

    @Before
    fun setup() {
        statusLogDao = mockk(relaxed = true)
        settingsDao = mockk(relaxed = true)
        context = mockk(relaxed = true)
        widgetUpdater = mockk(relaxed = true)
        repository = LocalUserRepository(statusLogDao, settingsDao, context, widgetUpdater)
    }

    @Test
    fun `getUser returns user with given id`() = runTest {
        val user = repository.getUser("user123")
        assertNotNull(user)
        assertEquals("user123", user?.id)
        assertEquals("Parceiro", user?.name)
    }

    @Test
    fun `updateStatus inserts log with correct mapping`() = runTest {
        val status = UserStatus(
            batteryLevel = 80,
            latitude = -23.5,
            longitude = -46.6,
            lastUpdated = 1000L,
            mood = "😊",
            onlineStatus = "online"
        )
        repository.updateStatus("partner", status)
        coVerify {
            statusLogDao.insertLog(
                StatusLogEntity(
                    userId = "partner",
                    batteryLevel = 80,
                    latitude = -23.5,
                    longitude = -46.6,
                    timestamp = 1000L,
                    mood = "😊",
                    onlineStatus = "online"
                )
            )
        }
    }

    @Test
    fun `observePartnerStatus maps log entity to user status`() = runTest {
        val logEntity = StatusLogEntity(
            userId = "partner",
            batteryLevel = 75,
            latitude = -23.5,
            longitude = -46.6,
            timestamp = 1000L,
            mood = "😊",
            onlineStatus = "online"
        )
        coEvery { statusLogDao.getLatestStatus("partner") } returns flowOf(logEntity)
        val status = repository.observePartnerStatus("anyPartnerId").first()
        assertEquals(-23.5, status.latitude, 0.0)
        assertEquals(-46.6, status.longitude, 0.0)
        assertEquals(75, status.batteryLevel)
        assertEquals(1000L, status.lastUpdated)
        assertEquals("😊", status.mood)
        assertEquals("online", status.onlineStatus)
    }

    @Test
    fun `observePartnerStatus returns default when log is null`() = runTest {
        coEvery { statusLogDao.getLatestStatus("partner") } returns flowOf(null)
        val status = repository.observePartnerStatus("anyPartnerId").first()
        assertEquals(0.0, status.latitude, 0.0)
        assertEquals("offline", status.onlineStatus)
    }
}
