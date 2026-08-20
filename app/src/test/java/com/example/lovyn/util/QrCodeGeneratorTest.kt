package com.example.lovyn.util

import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class QrCodeGeneratorTest {

    @Test
    fun `generateQrCode should return a bitmap`() {
        val bitmap = QrCodeGenerator.generateQrCode("lovyn://pair/LOV-123-456?addr=100.64.0.5&name=Alice")
        assertNotNull(bitmap)
    }
}
