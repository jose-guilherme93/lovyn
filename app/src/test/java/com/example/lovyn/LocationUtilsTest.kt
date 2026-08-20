package com.example.lovyn

import com.example.lovyn.data.model.MovementState
import com.example.lovyn.util.LocationUtils
import org.junit.Test
import org.junit.Assert.*

class LocationUtilsTest {

    @Test
    fun `test detectMovementState stationary`() {
        assertEquals(MovementState.STATIONARY, LocationUtils.detectMovementState(0.5, 10000)) // 0.18 km/h
        assertEquals(MovementState.STATIONARY, LocationUtils.detectMovementState(2.0, 10000)) // 0.72 km/h
    }

    @Test
    fun `test detectMovementState walking`() {
        assertEquals(MovementState.WALKING, LocationUtils.detectMovementState(15.0, 10000)) // 5.4 km/h
        assertEquals(MovementState.WALKING, LocationUtils.detectMovementState(30.0, 10000)) // 10.8 km/h
    }

    @Test
    fun `test detectMovementState driving`() {
        assertEquals(MovementState.DRIVING, LocationUtils.detectMovementState(100.0, 10000)) // 36 km/h
        assertEquals(MovementState.DRIVING, LocationUtils.detectMovementState(300.0, 10000)) // 108 km/h
    }

    @Test
    fun `test isPointInRadius within radius`() {
        val lat1 = -23.550520
        val lon1 = -46.633308
        val lat2 = -23.5506
        val lon2 = -46.6333
        assertTrue(LocationUtils.isPointInRadius(lat1, lon1, lat2, lon2, 100.0))
        assertFalse(LocationUtils.isPointInRadius(lat1, lon1, lat2, lon2, 5.0))
    }

    @Test
    fun `test isPointInRadius far away`() {
        val lat1 = -23.550520
        val lon1 = -46.633308
        val lat2 = -22.9068
        val lon2 = -43.1729
        assertFalse(LocationUtils.isPointInRadius(lat1, lon1, lat2, lon2, 1000.0))
        assertFalse(LocationUtils.isPointInRadius(lat1, lon1, lat2, lon2, 300000.0))
        assertTrue(LocationUtils.isPointInRadius(lat1, lon1, lat2, lon2, 400000.0))
    }

    @Test
    fun `isPointInRadius returns false for null island`() {
        val lat = -23.550520
        val lon = -46.633308
        assertFalse("0,0 should return false", LocationUtils.isPointInRadius(0.0, 0.0, lat, lon, 10000.0))
    }

    @Test
    fun `calculateDistance returns zero for same point`() {
        val d = LocationUtils.calculateDistance(-23.55, -46.63, -23.55, -46.63)
        assertEquals(0.0, d, 0.001)
    }

    @Test
    fun `calculateDistance between SP and Rio is approximately 360km`() {
        val d = LocationUtils.calculateDistance(-23.550520, -46.633308, -22.9068, -43.1729)
        // Expected ~360km
        assertEquals(360000.0, d, 50000.0)
    }

    @Test
    fun `calculateDistance between equator and pole is approximately 10000km`() {
        val d = LocationUtils.calculateDistance(0.0, 0.0, 90.0, 0.0)
        assertEquals(10000000.0, d, 200000.0)
    }

    @Test
    fun `formatDistance shows meters below 1000`() {
        assertEquals("500 m", LocationUtils.formatDistance(500.0))
    }

    @Test
    fun `formatDistance shows kilometers at or above 1000`() {
        assertEquals("1.0 km", LocationUtils.formatDistance(1000.0))
        assertEquals("1.5 km", LocationUtils.formatDistance(1500.0))
        assertEquals("10.2 km", LocationUtils.formatDistance(10200.0))
    }

    @Test
    fun `formatDistance rounds correctly`() {
        assertEquals("999 m", LocationUtils.formatDistance(999.0))
        assertEquals("1.0 km", LocationUtils.formatDistance(1000.0))
        assertEquals("1.0 km", LocationUtils.formatDistance(1049.0))
        assertEquals("1.1 km", LocationUtils.formatDistance(1050.0))
    }

    @Test
    fun `detectMovementState returns STATIONARY for zero distance`() {
        assertEquals(MovementState.STATIONARY, LocationUtils.detectMovementState(0.0, 10000))
    }

    @Test
    fun `detectMovementState returns STATIONARY for negative time delta`() {
        assertEquals(MovementState.STATIONARY, LocationUtils.detectMovementState(100.0, -1000))
    }

    @Test
    fun `detectMovementState returns STATIONARY for zero time delta`() {
        assertEquals(MovementState.STATIONARY, LocationUtils.detectMovementState(100.0, 0))
    }

    @Test
    fun `detectMovementState edge between stationary and walking`() {
        // 2.7m in 10s = 0.97 km/h -> STATIONARY (below 1 km/h)
        assertEquals(MovementState.STATIONARY, LocationUtils.detectMovementState(2.7, 10000))
        // 3.0m in 10s = 1.08 km/h -> WALKING (above 1 km/h)
        assertEquals(MovementState.WALKING, LocationUtils.detectMovementState(3.0, 10000))
    }

    @Test
    fun `detectMovementState edge between walking and driving`() {
        // 41.6m in 10s = 14.98 km/h -> WALKING (below 15 km/h)
        assertEquals(MovementState.WALKING, LocationUtils.detectMovementState(41.6, 10000))
        // 42.0m in 10s = 15.12 km/h -> DRIVING (above 15 km/h)
        assertEquals(MovementState.DRIVING, LocationUtils.detectMovementState(42.0, 10000))
    }
}
