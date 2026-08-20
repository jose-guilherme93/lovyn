package com.example.lovyn.util

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PairingLinkBuilderTest {

    @Test
    fun testBuildUriWithFingerprint() {
        val code = "LOV-123-456"
        val addr = "100.1.2.3"
        val name = "Test User"
        val fingerprint = "sha256:abc123def"
        
        val uri = PairingLinkBuilder.buildUri(code, addr, name, fingerprint)
        
        assertNotNull(uri)
        val parsed = Uri.parse(uri)
        assertEquals("lovyn", parsed.scheme)
        assertEquals("pair", parsed.authority)
        assertEquals("/$code", parsed.path)
        assertEquals(addr, parsed.getQueryParameter("addr"))
        assertEquals(name, parsed.getQueryParameter("name"))
        assertEquals(fingerprint, parsed.getQueryParameter("fp"))
    }

    @Test
    fun testParseUriWithFingerprint() {
        val uri = "lovyn://pair/LOV-789-012?addr=100.10.20.30&name=Partner&fp=sha256:xyz789"
        
        val info = PairingLinkBuilder.parseUri(uri)
        
        assertNotNull(info)
        assertEquals("LOV-789-012", info!!.code)
        assertEquals("100.10.20.30", info.addr)
        assertEquals("Partner", info.name)
        assertEquals("sha256:xyz789", info.fingerprint)
    }

    @Test
    fun testParseUriWithoutFingerprint() {
        val uri = "lovyn://pair/LOV-000-111?addr=100.0.0.1&name=OldUser"
        
        val info = PairingLinkBuilder.parseUri(uri)
        
        assertNotNull(info)
        assertEquals("LOV-000-111", info!!.code)
        assertEquals("100.0.0.1", info.addr)
        assertEquals("OldUser", info.name)
        assertNull(info.fingerprint)
    }

    @Test
    fun testParseInvalidUri() {
        val uri = "invalid://pair/LOV-000-111?addr=100.0.0.1&name=OldUser"
        assertNull(PairingLinkBuilder.parseUri(uri))
        
        val uri2 = "lovyn://invalid/LOV-000-111?addr=100.0.0.1&name=OldUser"
        assertNull(PairingLinkBuilder.parseUri(uri2))
        
        val uri3 = "lovyn://pair/?addr=100.0.0.1&name=OldUser"
        assertNull(PairingLinkBuilder.parseUri(uri3))
    }
}
