package com.example.lovyn.util

import org.junit.Assert.*
import org.junit.Test

class StorageManagerTest {

    @Test
    fun `isEligibleForCleanup returns true for past date`() {
        val pastDate = System.currentTimeMillis() - 1000
        assertTrue(StorageManager.isEligibleForCleanup(pastDate))
    }

    @Test
    fun `isEligibleForCleanup returns false for future date`() {
        val futureDate = System.currentTimeMillis() + 100_000
        assertFalse(StorageManager.isEligibleForCleanup(futureDate))
    }

    @Test
    fun `isEligibleForCleanup returns false for null date`() {
        assertFalse(StorageManager.isEligibleForCleanup(null))
    }

    @Test
    fun `calculateCleanupDate returns future timestamp`() {
        val cleanupDate = StorageManager.calculateCleanupDate(30)
        assertTrue(cleanupDate > System.currentTimeMillis())
    }

    @Test
    fun `buildStorageBreakdown sets correct totalMediaSizeBytes`() {
        val result = StorageManager.buildStorageBreakdown(
            imageSize = 1000L,
            videoSize = 2000L,
            audioSize = 500L,
            fileSize = 500L,
            freeBytes = 10_000L,
            totalBytes = 100_000L
        )
        assertEquals(4000L, result.totalMediaSizeBytes)
        assertEquals(1000L, result.imageBytes)
        assertEquals(2000L, result.videoBytes)
        assertEquals(500L, result.audioBytes)
        assertEquals(500L, result.documentBytes)
    }
}
