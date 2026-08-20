package com.example.lovyn.ui.screens

import android.app.Application
import android.content.Context
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.data.repository.SettingsRepository
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.data.local.dao.SettingsDao
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)

class SettingsViewModelTest {
    private lateinit var application: Application
    private lateinit var settingsRepo: SettingsRepository
    private lateinit var settingsDao: SettingsDao
    private lateinit var viewModel: SettingsViewModel
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        mockkStatic(android.util.Log::class)
        every { android.util.Log.e(any(), any()) } returns 0
        every { android.util.Log.e(any(), any(), any()) } returns 0
        every { android.util.Log.d(any(), any()) } returns 0

        application = mockk(relaxed = true)
        settingsDao = mockk(relaxed = true)
        settingsRepo = mockk(relaxed = true)

        every { application.applicationContext } returns application

        mockkObject(RepositoryProvider)
        every { RepositoryProvider.getSettingsRepository(any()) } returns settingsRepo
        coEvery { settingsRepo.getSettingsSync() } returns SettingsEntity()

        mockkObject(DatabaseProvider)
        val mockDatabase = mockk<com.example.lovyn.data.local.AppDatabase>(relaxed = true)
        every { mockDatabase.settingsDao() } returns settingsDao
        every { DatabaseProvider.getDatabase(any()) } returns mockDatabase

        viewModel = SettingsViewModel(application)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `isDebugMode starts as false`() {
        assertFalse(viewModel.isDebugMode)
    }

    @Test
    fun `toggleDebugMode enables when called once`() {
        viewModel.toggleDebugMode()
        assertTrue(viewModel.isDebugMode)
    }

    @Test
    fun `toggleDebugMode disables when called twice`() {
        viewModel.toggleDebugMode()
        viewModel.toggleDebugMode()
        assertFalse(viewModel.isDebugMode)
    }
}
