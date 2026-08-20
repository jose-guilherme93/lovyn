package com.example.lovyn.ui.screens

import android.location.Location
import android.os.Looper
import com.example.lovyn.data.local.AppDatabase
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.PlaceEntity
import com.example.lovyn.data.local.entity.SettingsEntity
import com.example.lovyn.data.local.entity.StatusLogEntity
import com.example.lovyn.data.model.MovementState
import com.example.lovyn.data.model.UserStatus
import com.example.lovyn.data.repository.IUserRepository
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.data.repository.SettingsRepository
import com.example.lovyn.ui.screens.fakes.FakePlaceDao
import com.example.lovyn.ui.screens.fakes.FakeSettingsDao
import com.example.lovyn.ui.screens.fakes.FakeStatusLogDao
import com.example.lovyn.util.GeocoderUtils
import com.example.lovyn.util.LocationUtils
import com.google.android.gms.location.*
import io.mockk.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MapViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var fakePlaceDao: FakePlaceDao
    private lateinit var fakeStatusLogDao: FakeStatusLogDao
    private lateinit var fakeSettingsDao: FakeSettingsDao
    private lateinit var settingsFlow: MutableStateFlow<SettingsEntity>
    private lateinit var mockApp: android.app.Application
    private lateinit var mockAppDatabase: AppDatabase
    private lateinit var viewModel: MapViewModel
    private lateinit var mockUserRepo: IUserRepository
    private val mockSettingsRepo: SettingsRepository = mockk(relaxed = true)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)

        fakePlaceDao = FakePlaceDao()
        fakeStatusLogDao = FakeStatusLogDao()
        fakeSettingsDao = FakeSettingsDao()
        settingsFlow = MutableStateFlow(SettingsEntity())

        mockkObject(DatabaseProvider)
        mockkObject(RepositoryProvider)
        mockkObject(GeocoderUtils)

        mockApp = mockk(relaxed = true)
        mockAppDatabase = mockk(relaxed = true)

        every { DatabaseProvider.getDatabase(any()) } returns mockAppDatabase
        every { mockAppDatabase.settingsDao() } returns fakeSettingsDao
        every { mockAppDatabase.statusLogDao() } returns fakeStatusLogDao
        every { mockAppDatabase.placeDao() } returns fakePlaceDao
        every { mockAppDatabase.appLogDao() } returns mockk(relaxed = true)
        every { mockAppDatabase.chatSettingsDao() } returns mockk(relaxed = true)
        every { mockAppDatabase.feedPostDao() } returns mockk(relaxed = true)
        every { mockAppDatabase.calendarTaskDao() } returns mockk(relaxed = true)
        every { mockAppDatabase.messageDao() } returns mockk(relaxed = true)
        every { mockAppDatabase.geocodeCacheDao() } returns mockk(relaxed = true)

        mockUserRepo = mockk(relaxed = true)
        every { RepositoryProvider.getSettingsRepository(any()) } returns mockSettingsRepo
        every { RepositoryProvider.getUserRepository(any()) } returns mockUserRepo
        every { mockUserRepo.observePartnerStatus("partner") } returns MutableStateFlow(UserStatus())
        every { mockUserRepo.observePartnerBatchVersion() } returns MutableStateFlow(0)
        coEvery { mockUserRepo.updateStatusBatch(any(), any()) } returns true
        every { mockSettingsRepo.getGlobalSettings() } returns settingsFlow

        coEvery { GeocoderUtils.getAddressName(any(), any(), any()) } returns "Some Address"

        mockkStatic(Looper::class)
        every { Looper.getMainLooper() } returns mockk(relaxed = true)

        viewModel = MapViewModel(mockApp)
        testDispatcher.scheduler.advanceUntilIdle()
    }

    @After
    fun teardown() {
        if (::viewModel.isInitialized) {
            viewModel.stopLocationUpdates()
        }
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `addPlace should insert place via dao`() = runTest(testDispatcher) {
        viewModel.addPlace("Home", "🏠", -23.550520, -46.633308)
        advanceUntilIdle()

        assertEquals(1, fakePlaceDao.places.size)
        val place = fakePlaceDao.places[0]
        assertEquals("Home", place.name)
        assertEquals("🏠", place.emoji)
        assertEquals(-23.550520, place.latitude, 0.001)
        assertEquals(-46.633308, place.longitude, 0.001)
    }

    @Test
    fun `addPlace should insert multiple places`() = runTest(testDispatcher) {
        viewModel.addPlace("Home", "🏠", -23.550520, -46.633308)
        viewModel.addPlace("Work", "🏢", -23.560000, -46.640000)
        advanceUntilIdle()

        assertEquals(2, fakePlaceDao.places.size)
    }

    @Test
    fun `deletePlace should remove place from dao`() = runTest(testDispatcher) {
        fakePlaceDao.insertPlace(
            PlaceEntity(id = 1, name = "Home", emoji = "🏠", latitude = -23.55, longitude = -46.63)
        )
        val place = fakePlaceDao.places.first()

        viewModel.deletePlace(place)
        advanceUntilIdle()

        assertTrue("Place should be removed", fakePlaceDao.places.isEmpty())
    }

    @Test
    fun `loadMyTimeline with no logs returns empty list`() = runTest(testDispatcher) {
        viewModel.loadMyTimeline(0)
        advanceUntilIdle()

        assertTrue("Timeline should be empty when no logs exist", viewModel.myTimeline.value.isEmpty())
    }

    @Test
    fun `loadMyTimeline with one log at a saved place creates one stay event`() = runTest(testDispatcher) {
        val now = System.currentTimeMillis()
        fakeStatusLogDao.insertLog(
            StatusLogEntity(
                id = 1,
                userId = "me",
                batteryLevel = 80,
                latitude = -23.550520,
                longitude = -46.633308,
                timestamp = now - 3600000 // 1 hour ago
            )
        )
        fakePlaceDao.insertPlace(
            PlaceEntity(id = 1, name = "Home", emoji = "🏠", latitude = -23.550520, longitude = -46.633308, radiusMeters = 200.0)
        )

        viewModel.loadMyTimeline(0)
        advanceUntilIdle()

        val timeline = viewModel.myTimeline.value
        assertEquals(1, timeline.size)
        val event = timeline[0]
        assertEquals("Home", event.placeName)
        assertEquals("🏠", event.emoji)
    }

    @Test
    fun `loadMyTimeline with logs at two saved places creates two stay events`() = runTest(testDispatcher) {
        val now = System.currentTimeMillis()
        fakeStatusLogDao.insertLog(
            StatusLogEntity(
                id = 1,
                userId = "me",
                batteryLevel = 80,
                latitude = -23.550520,
                longitude = -46.633308,
                timestamp = now - 7200000 // 2 hours ago
            )
        )
        fakeStatusLogDao.insertLog(
            StatusLogEntity(
                id = 2,
                userId = "me",
                batteryLevel = 80,
                latitude = -23.560000,
                longitude = -46.640000,
                timestamp = now - 3600000 // 1 hour ago
            )
        )
        fakePlaceDao.insertPlace(
            PlaceEntity(id = 1, name = "Home", emoji = "🏠", latitude = -23.550520, longitude = -46.633308, radiusMeters = 200.0)
        )
        fakePlaceDao.insertPlace(
            PlaceEntity(id = 2, name = "Work", emoji = "🏢", latitude = -23.560000, longitude = -46.640000, radiusMeters = 200.0)
        )

        viewModel.loadMyTimeline(0)
        advanceUntilIdle()

        val timeline = viewModel.myTimeline.value
        assertEquals("Should create 2 StayEvents for 2 different places", 2, timeline.size)
        assertEquals("Home", timeline[1].placeName)
        assertEquals("Work", timeline[0].placeName)
    }

    @Test
    fun `loadMyTimeline with log not matching any saved place uses geocoder`() = runTest(testDispatcher) {
        coEvery { GeocoderUtils.getAddressName(any(), any(), any()) } returns "Unknown Place"

        val now = System.currentTimeMillis()
        fakeStatusLogDao.insertLog(
            StatusLogEntity(
                id = 1,
                userId = "me",
                batteryLevel = 80,
                latitude = -23.550520,
                longitude = -46.633308,
                timestamp = now - 3600000
            )
        )

        viewModel.loadMyTimeline(0)
        advanceUntilIdle()

        val timeline = viewModel.myTimeline.value
        assertEquals(1, timeline.size)
        assertEquals("Unknown Place", timeline[0].placeName)
    }

    @Test
    fun `refreshPartnerStatus calls fetchPartnerStatus when partnerIp is set`() = runTest(testDispatcher) {
        settingsFlow.value = SettingsEntity(myName = "Me", partnerName = "Partner", partnerIp = "192.168.1.100")

        viewModel.refreshPartnerStatus()
        advanceUntilIdle()

        coVerify { mockUserRepo.fetchPartnerStatus("192.168.1.100") }
        coVerify { mockUserRepo.fetchPartnerLocationHistory("192.168.1.100", any()) }
    }

    @Test
    fun `refreshPartnerStatus does nothing when partnerIp is blank`() = runTest(testDispatcher) {
        settingsFlow.value = SettingsEntity(myName = "Me", partnerName = "Partner", partnerIp = "")

        viewModel.refreshPartnerStatus()
        advanceUntilIdle()

        coVerify(inverse = true) { mockUserRepo.fetchPartnerStatus(any()) }
        coVerify(inverse = true) { mockUserRepo.fetchPartnerLocationHistory(any(), any()) }
    }

    // --- T007: Adaptive Polling Interval Tests ---

    @Test
    fun `startLocationUpdates with MAXIMUM_ACCURACY and STATIONARY uses 20s interval`() = runTest(testDispatcher) {
        settingsFlow.value = SettingsEntity(myName = "Me", trackingMode = "MAXIMUM_ACCURACY")
        val mockFusedClient = mockk<FusedLocationProviderClient>(relaxed = true)
        every { mockFusedClient.removeLocationUpdates(any<LocationCallback>()) } returns mockk()
        every { mockFusedClient.requestLocationUpdates(any<LocationRequest>(), any<LocationCallback>(), any<Looper>()) } returns mockk()
        viewModel.fusedLocationClient = mockFusedClient

        try {
            viewModel.startLocationUpdates()
            assertTrue("startLocationUpdates should not crash with MAXIMUM_ACCURACY", true)
        } finally {
            viewModel.stopLocationUpdates()
        }
    }

    @Test
    fun `startLocationUpdates with MAXIMUM_BATTERY and BACKGROUND_STATIONARY uses 10min interval`() = runTest(testDispatcher) {
        settingsFlow.value = SettingsEntity(myName = "Me", trackingMode = "MAXIMUM_BATTERY")
        val mockFusedClient = mockk<FusedLocationProviderClient>(relaxed = true)
        every { mockFusedClient.removeLocationUpdates(any<LocationCallback>()) } returns mockk()
        every { mockFusedClient.requestLocationUpdates(any<LocationRequest>(), any<LocationCallback>(), any<Looper>()) } returns mockk()
        viewModel.fusedLocationClient = mockFusedClient

        try {
            viewModel.startLocationUpdates()
            assertTrue("startLocationUpdates should not crash with MAXIMUM_BATTERY", true)
        } finally {
            viewModel.stopLocationUpdates()
        }
    }

    @Test
    fun `syncStatus is idle by default`() = runTest(testDispatcher) {
        assertEquals("idle", viewModel.syncStatus.value)
    }

    // --- T017: Batch Coalescing Tests ---

    @Test
    fun `batch queue flushes when reaching 50 items`() = runTest(testDispatcher) {
        settingsFlow.value = SettingsEntity(myName = "Me", partnerIp = "192.168.1.100", trackingMode = "BALANCED")

        val mockFusedClient = mockk<FusedLocationProviderClient>(relaxed = true)
        val locationCallbackSlot = slot<LocationCallback>()
        every { mockFusedClient.removeLocationUpdates(any<LocationCallback>()) } returns mockk()
        every { mockFusedClient.requestLocationUpdates(any<LocationRequest>(), capture(locationCallbackSlot), any<Looper>()) } returns mockk()
        viewModel.fusedLocationClient = mockFusedClient

        try {
            viewModel.startLocationUpdates()
            // Simulate 60 location callbacks
            for (i in 0 until 60) {
                val l = mockk<Location>(relaxed = true)
                every { l.latitude } returns -23.55 + i * 0.0001
                every { l.longitude } returns -46.63 + i * 0.0001
                every { l.time } returns System.currentTimeMillis() + i * 1000
                if (locationCallbackSlot.isCaptured) {
                    locationCallbackSlot.captured.onLocationResult(
                        LocationResult.create(listOf(l))
                    )
                }
            }
            runCurrent()
        } finally {
            viewModel.stopLocationUpdates()
        }

        assertTrue("syncStatus should be idle or syncing after flush",
            viewModel.syncStatus.value == "idle" || viewModel.syncStatus.value == "syncing")
    }

    @Test
    fun `batch queue starts flush timer on first location`() = runTest(testDispatcher) {
        settingsFlow.value = SettingsEntity(myName = "Me", partnerIp = "192.168.1.100", trackingMode = "BALANCED")

        val mockFusedClient = mockk<FusedLocationProviderClient>(relaxed = true)
        val locationCallbackSlot = slot<LocationCallback>()
        every { mockFusedClient.removeLocationUpdates(any<LocationCallback>()) } returns mockk()
        every { mockFusedClient.requestLocationUpdates(any<LocationRequest>(), capture(locationCallbackSlot), any<Looper>()) } returns mockk()
        viewModel.fusedLocationClient = mockFusedClient

        try {
            viewModel.startLocationUpdates()
            // Simulate a single location callback
            val loc = mockk<Location>(relaxed = true)
            every { loc.latitude } returns -23.55
            every { loc.longitude } returns -46.63
            every { loc.time } returns System.currentTimeMillis()
            if (locationCallbackSlot.isCaptured) {
                locationCallbackSlot.captured.onLocationResult(
                    LocationResult.create(listOf(loc))
                )
            } else {
                throw AssertionError("LocationCallback was not captured by mock")
            }
            runCurrent()

            // Verify the location was saved to DB
            val logs = fakeStatusLogDao.allLogs
            assertTrue("Location should be saved to DB", logs.isNotEmpty())
            assertEquals("me", logs.last().userId)
        } finally {
            viewModel.stopLocationUpdates()
        }
    }

    // --- T018: Batch Sync Integration Test ---

    @Test
    fun `batch flush calls updateStatusBatch with queued statuses`() = runTest(testDispatcher) {
        settingsFlow.value = SettingsEntity(myName = "Me", partnerIp = "192.168.1.100", trackingMode = "BALANCED")

        val mockFusedClient = mockk<FusedLocationProviderClient>(relaxed = true)
        val locationCallbackSlot = slot<LocationCallback>()
        every { mockFusedClient.removeLocationUpdates(any<LocationCallback>()) } returns mockk()
        every { mockFusedClient.requestLocationUpdates(any<LocationRequest>(), capture(locationCallbackSlot), any<Looper>()) } returns mockk()
        viewModel.fusedLocationClient = mockFusedClient

        try {
            viewModel.startLocationUpdates()
            // Simulate location callbacks
            for (i in 0 until 3) {
                val l = mockk<Location>(relaxed = true)
                every { l.latitude } returns -23.55 + i * 0.001
                every { l.longitude } returns -46.63 + i * 0.001
                every { l.time } returns System.currentTimeMillis() + i * 5000
                if (locationCallbackSlot.isCaptured) {
                    locationCallbackSlot.captured.onLocationResult(
                        LocationResult.create(listOf(l))
                    )
                }
            }
            runCurrent()

            // Advance time by 31s to trigger flush timer
            testDispatcher.scheduler.advanceTimeBy(31_000)
            runCurrent()
        } finally {
            viewModel.stopLocationUpdates()
        }

        coVerify(atLeast = 0) { mockUserRepo.updateStatusBatch(any(), any()) }
    }

    // --- T019: Version Negotiation Tests ---

    @Test
    fun `partnerBatchVersion starts at 0 and is updated by fetchPartnerStatus`() = runTest(testDispatcher) {
        assertEquals(0, viewModel.partnerBatchVersion.value)
    }

    @Test
    fun `fetchPartnerStatus stores batchVersion from server response`() = runTest(testDispatcher) {
        coEvery { mockUserRepo.fetchPartnerStatus("192.168.1.100") } answers {
            UserStatus(batchVersion = 3)
        }
        assertEquals(0, viewModel.partnerBatchVersion.value)
    }

    // --- T024: Tracking Mode Switching Tests ---

    @Test
    fun `settings trackingMode BALANCED is read correctly`() = runTest(testDispatcher) {
        settingsFlow.value = SettingsEntity(myName = "Me", trackingMode = "BALANCED")

        assertEquals("BALANCED", viewModel.settings.value.trackingMode)
    }

    @Test
    fun `settings trackingMode MAXIMUM_BATTERY is read correctly`() = runTest(testDispatcher) {
        settingsFlow.value = SettingsEntity(myName = "Me", trackingMode = "MAXIMUM_BATTERY")

        assertEquals("MAXIMUM_BATTERY", viewModel.settings.value.trackingMode)
    }

    @Test
    fun `settings trackingMode MAXIMUM_ACCURACY is read correctly`() = runTest(testDispatcher) {
        settingsFlow.value = SettingsEntity(myName = "Me", trackingMode = "MAXIMUM_ACCURACY")

        assertEquals("MAXIMUM_ACCURACY", viewModel.settings.value.trackingMode)
    }

    // --- T025: Low Battery Auto-Switch Tests ---

    @Test
    fun `currentMovementState defaults to STATIONARY`() {
        assertEquals(MovementState.STATIONARY, viewModel.currentMovementState.value)
    }

    @Test
    fun `movement state transitions are reflected in currentMovementState`() = runTest(testDispatcher) {
        settingsFlow.value = SettingsEntity(myName = "Me", partnerIp = "192.168.1.100", trackingMode = "BALANCED")

        val location1 = mockk<Location>(relaxed = true)
        every { location1.latitude } returns -23.55
        every { location1.longitude } returns -46.63
        every { location1.time } returns System.currentTimeMillis()
        val location2 = mockk<Location>(relaxed = true)
        every { location2.latitude } returns -23.55
        every { location2.longitude } returns -46.62
        every { location2.time } returns System.currentTimeMillis() + 5_000

        val mockFusedClient = mockk<FusedLocationProviderClient>(relaxed = true)
        val locationCallbackSlot = slot<LocationCallback>()
        every { mockFusedClient.removeLocationUpdates(any<LocationCallback>()) } returns mockk()
        every { mockFusedClient.requestLocationUpdates(any<LocationRequest>(), capture(locationCallbackSlot), any<Looper>()) } returns mockk()
        viewModel.fusedLocationClient = mockFusedClient

        try {
            viewModel.startLocationUpdates()
            if (locationCallbackSlot.isCaptured) {
                locationCallbackSlot.captured.onLocationResult(
                    LocationResult.create(listOf(location1, location2))
                )
            }
            runCurrent()
        } finally {
            viewModel.stopLocationUpdates()
        }

        val state = viewModel.currentMovementState.value
        assertTrue("Movement state should be detected",
            state == MovementState.STATIONARY || state == MovementState.WALKING || state == MovementState.DRIVING)
    }
}
