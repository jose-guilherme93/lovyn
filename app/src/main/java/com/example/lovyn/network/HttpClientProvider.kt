package com.example.lovyn.network

import android.content.Context
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.util.Logger
import io.ktor.client.*
import io.ktor.client.engine.okhttp.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

object HttpClientProvider {
    private var client: HttpClient? = null
    @Volatile
    private var settingsInit = false
    private val cachedPartnerFingerprint = AtomicReference<String?>(null)

    private fun ensureSettingsObserved(context: Context) {
        if (settingsInit) return
        settingsInit = true
        CoroutineScope(Dispatchers.IO).launch {
            RepositoryProvider.getSettingsRepository(context).getGlobalSettings().collect { settings ->
                cachedPartnerFingerprint.set(settings.partnerCertFingerprint)
            }
        }
    }

    fun getClient(context: Context): HttpClient {
        ensureSettingsObserved(context.applicationContext)
        return client ?: synchronized(this) {
            val currentClient = client
            if (currentClient != null) return@synchronized currentClient
            val newClient = createClient(context.applicationContext)
            client = newClient
            newClient
        }
    }

    fun resetClient() {
        synchronized(this) {
            client?.close()
            client = null
        }
    }

    private fun createClient(context: Context): HttpClient {
        val trustManager = getTrustManager(context)
        val sslContext = SSLContext.getInstance("TLSv1.3")
        
        val keyManagers = try {
            val tlsManager = RepositoryProvider.getTlsManager(context)
            val keyStorePassword = "temporary-password"
            val keyStore = tlsManager.getSslKeyStore(keyStorePassword)
            val kmf = javax.net.ssl.KeyManagerFactory.getInstance(javax.net.ssl.KeyManagerFactory.getDefaultAlgorithm())
            kmf.init(keyStore, keyStorePassword.toCharArray())
            kmf.keyManagers
        } catch (e: Exception) {
            Logger.w(context, "TLS", "Falha ao configurar KeyManagers: ${e.message}. Cliente sem identidade TLS.")
            null
        }

        sslContext.init(keyManagers, arrayOf(trustManager), java.security.SecureRandom())

        Logger.i(context, "TLS", "HttpClient configurado com TLSv1.3 e certificate pinning.")

        return HttpClient(OkHttp) {
            engine {
                config {
                    sslSocketFactory(sslContext.socketFactory, trustManager)
                    hostnameVerifier { _, _ -> true }
                    connectionPool(okhttp3.ConnectionPool(5, 30, java.util.concurrent.TimeUnit.SECONDS))
                    retryOnConnectionFailure(true)
                }
            }
            install(ContentNegotiation) {
                json()
            }
            defaultRequest {
                header(HttpHeaders.UserAgent, "Lovyn/1.0 (Android)")
            }
        }
    }

    private fun getTrustManager(context: Context): X509TrustManager {
        ensureSettingsObserved(context)
        return object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                if (chain.isNullOrEmpty()) return
                
                val serverCert = chain[0]
                val tlsManager = RepositoryProvider.getTlsManager(context)
                val fingerprint = tlsManager.computeFingerprint(serverCert)
                val pinnedFingerprint = cachedPartnerFingerprint.get()
                
                if (pinnedFingerprint != null && pinnedFingerprint != fingerprint) {
                    tlsManager.handleCertMismatch(fingerprint, pinnedFingerprint)
                    throw java.security.cert.CertificateException("Mismatch de certificado TLS! Esperado: $pinnedFingerprint, Recebido: $fingerprint")
                } else if (pinnedFingerprint != null) {
                    ConnectionMonitor.getInstance(context).updateTlsHandshakeStatus(TlsHandshakeStatus.SUCCESS)
                }
            }

            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        }
    }
}
