package com.example.lovyn.data.repository

import com.example.lovyn.data.local.dao.AppLogDao
import com.example.lovyn.data.local.entity.AppLogEntity
import com.example.lovyn.data.local.entity.LogLevel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class LogRepositoryImplTest {
    private lateinit var appLogDao: AppLogDao
    private lateinit var repository: LogRepositoryImpl

    @Before
    fun setup() {
        appLogDao = mockk(relaxed = true)
        repository = LogRepositoryImpl(appLogDao)
    }

    @Test
    fun `insertLog calls dao`() = runTest {
        repository.insertLog(level = LogLevel.INFO, tag = "Test", message = "Msg", timestamp = 1000L)
        coVerify { appLogDao.insertLog(AppLogEntity(timestamp = 1000L, level = LogLevel.INFO, tag = "Test", message = "Msg")) }
    }

    @Test
    fun `insertLogs calls dao`() = runTest {
        val logs = listOf(
            AppLogEntity(timestamp = 1L, level = LogLevel.INFO, tag = "T", message = "M1"),
            AppLogEntity(timestamp = 2L, level = LogLevel.ERROR, tag = "T", message = "M2")
        )
        repository.insertLogs(logs)
        coVerify { appLogDao.insertLogs(logs) }
    }

    @Test
    fun `getAllLogs returns flow from dao`() = runTest {
        val expected = listOf(AppLogEntity(timestamp = 1L, level = LogLevel.INFO, tag = "T", message = "M"))
        coEvery { appLogDao.getAllLogs() } returns flowOf(expected)
        val result = repository.getAllLogs().first()
        assertEquals(expected, result)
    }

    @Test
    fun `getLogsByLevel returns filtered flow from dao`() = runTest {
        val expected = listOf(AppLogEntity(timestamp = 1L, level = LogLevel.ERROR, tag = "T", message = "M"))
        coEvery { appLogDao.getLogsByLevel(LogLevel.ERROR) } returns flowOf(expected)
        val result = repository.getLogsByLevel(LogLevel.ERROR).first()
        assertEquals(expected, result)
    }

    @Test
    fun `deleteAllLogs calls dao`() = runTest {
        repository.deleteAllLogs()
        coVerify { appLogDao.deleteAllLogs() }
    }

    @Test
    fun `deleteOldestLogs calls dao with count`() = runTest {
        repository.deleteOldestLogs(10)
        coVerify { appLogDao.deleteOldestLogs(10) }
    }

    @Test
    fun `getLogCount returns from dao`() = runTest {
        coEvery { appLogDao.getLogCount() } returns 42
        val count = repository.getLogCount()
        assertEquals(42, count)
    }

    @Test
    fun `estimatedSize returns from dao`() = runTest {
        coEvery { appLogDao.estimatedSize() } returns 2048L
        val size = repository.estimatedSize()
        assertEquals(2048L, size)
    }
}
