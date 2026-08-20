package com.example.lovyn.util

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class MediaOptimizerTest {

    @Test
    fun `shouldCompressImage returns true for files larger than 100KB`() {
        val largeFile = File.createTempFile("large_img", ".jpg").apply {
            writeBytes(ByteArray(200 * 1024))
        }
        val result = runBlockingTest { MediaOptimizer.shouldCompressImage(largeFile) }
        assertTrue(result)
        largeFile.delete()
    }

    @Test
    fun `shouldCompressImage returns false for files smaller than 100KB`() {
        val smallFile = File.createTempFile("small_img", ".jpg").apply {
            writeBytes(ByteArray(50 * 1024))
        }
        val result = runBlockingTest { MediaOptimizer.shouldCompressImage(smallFile) }
        assertFalse(result)
        smallFile.delete()
    }

    @Test
    fun `shouldCompressVideo returns true for files larger than 500KB`() {
        val largeFile = File.createTempFile("large_vid", ".mp4").apply {
            writeBytes(ByteArray(1024 * 1024))
        }
        val result = runBlockingTest { MediaOptimizer.shouldCompressVideo(largeFile) }
        assertTrue(result)
        largeFile.delete()
    }

    @Test
    fun `shouldCompressVideo returns false for files smaller than 500KB`() {
        val smallFile = File.createTempFile("small_vid", ".mp4").apply {
            writeBytes(ByteArray(100 * 1024))
        }
        val result = runBlockingTest { MediaOptimizer.shouldCompressVideo(smallFile) }
        assertFalse(result)
        smallFile.delete()
    }

    private fun runBlockingTest(block: suspend () -> Boolean): Boolean {
        return kotlinx.coroutines.runBlocking { block() }
    }
}
