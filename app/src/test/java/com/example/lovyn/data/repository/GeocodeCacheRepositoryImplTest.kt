package com.example.lovyn.data.repository

import com.example.lovyn.data.local.dao.GeocodeCacheDao
import com.example.lovyn.data.local.entity.GeocodeCacheEntity
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class GeocodeCacheRepositoryImplTest {
    private lateinit var geocodeCacheDao: GeocodeCacheDao
    private lateinit var repository: GeocodeCacheRepositoryImpl

    @Before
    fun setup() {
        geocodeCacheDao = mockk(relaxed = true)
        repository = GeocodeCacheRepositoryImpl(geocodeCacheDao)
    }

    @Test
    fun `insertCache calls dao`() = runTest {
        val cache = GeocodeCacheEntity("1,1", "Address")
        repository.insertCache(cache)
        coVerify { geocodeCacheDao.insertCache(cache) }
    }

    @Test
    fun `getCachedAddress returns entity from dao`() = runTest {
        val expected = GeocodeCacheEntity("1,1", "Address")
        coEvery { geocodeCacheDao.getCachedAddress("1,1") } returns expected
        val result = repository.getCachedAddress("1,1")
        assertEquals(expected, result)
    }

    @Test
    fun `getCachedAddress returns null when not found`() = runTest {
        coEvery { geocodeCacheDao.getCachedAddress("unknown") } returns null
        val result = repository.getCachedAddress("unknown")
        assertNull(result)
    }

    @Test
    fun `deleteOldCache calls dao with expiry`() = runTest {
        repository.deleteOldCache(1000L)
        coVerify { geocodeCacheDao.deleteOldCache(1000L) }
    }
}
