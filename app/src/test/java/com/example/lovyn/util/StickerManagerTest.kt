package com.example.lovyn.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StickerManagerTest {

    @Test
    fun supportedStickerExtensions_areRecognized() {
        assertTrue(StickerManager.isSupportedStickerExtension("webp"))
        assertTrue(StickerManager.isSupportedStickerExtension("png"))
        assertTrue(StickerManager.isSupportedStickerExtension("gif"))
        assertFalse(StickerManager.isSupportedStickerExtension("jpg"))
        assertFalse(StickerManager.isSupportedStickerExtension(null))
    }
}
