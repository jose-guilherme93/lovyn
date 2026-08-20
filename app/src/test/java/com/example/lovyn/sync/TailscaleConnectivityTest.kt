package com.example.lovyn.sync

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class TailscaleConnectivityTest {

    private lateinit var application: Application
    private lateinit var vpnManager: VpnTunnelManager
    private val testKey = "tskey-auth-k4MnAS29gz11CNTRL-MVfbneMxmCiki2desbDNCiDgAkwHQgCwh"

    @Before
    fun setup() {
        application = ApplicationProvider.getApplicationContext()
        vpnManager = RepositoryProvider.getVpnTunnelManager(application)
    }

    @Test
    fun testTailscaleConnectionAndIpAcquisition() = runBlocking {
        println("Iniciando teste de conexão Tailscale...")
        
        // 1. Iniciar conexão
        vpnManager.connect(testKey, "test-device-lovyn")
        
        // 2. Aguardar IP (Polling)
        var receivedIp: String? = null
        val timeout = 120000L // 2 minutos
        val startTime = System.currentTimeMillis()
        
        while (System.currentTimeMillis() - startTime < timeout) {
            receivedIp = vpnManager.getTailscaleIp()
            if (receivedIp != null && receivedIp.startsWith("100.")) {
                println("IP recebido com sucesso: $receivedIp")
                break
            }
            delay(2000)
            println("Aguardando IP... status: ${vpnManager.state.value.status}")
        }
        
        assertNotNull("Não foi possível obter o IP do Tailscale dentro do timeout", receivedIp)
        assertTrue("IP inválido: $receivedIp", receivedIp!!.startsWith("100."))
        
        // 3. Verificar DNS
        val dnsName = vpnManager.getTailscaleDnsName()
        println("DNS Name: $dnsName")
        assertNotNull("DNS Name não deve ser nulo", dnsName)
    }
}
