package com.example.lovyn.network

import android.content.Context
import android.util.Base64
import com.example.lovyn.data.local.DatabaseProvider
import com.example.lovyn.data.local.entity.DeviceCertEntity
import com.example.lovyn.data.local.entity.PinnedPeerCertEntity
import com.example.lovyn.data.repository.RepositoryProvider
import com.example.lovyn.util.Logger
import io.ktor.network.tls.certificates.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.security.*
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.*
import javax.security.auth.x500.X500Principal

class TlsManager(private val context: Context) {
    private val androidKeyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private val KEY_ALIAS = "lovyn-identity"
    private var cachedServerKeyStore: KeyStore? = null

    init {
        cachedServerKeyStore = loadKeyStoreFromFile()
    }

    suspend fun getOrCreateMyCert(): DeviceCertEntity = withContext(Dispatchers.IO) {
        val db = DatabaseProvider.getDatabase(context)
        val current = db.deviceCertDao().getCurrentCert()
        val certExists = cachedServerKeyStore != null || getMyCertificate() != null

        if (current != null && certExists) {
            val regenerated = ensureServerKeyStoreAvailable()
            if (regenerated) {
                // PKCS12 foi recriado com novo certificado — ler entidade atualizada do Room
                val updated = db.deviceCertDao().getCurrentCert()
                if (updated != null) {
                    Logger.i(context, "TLS", "PKCS12 recriado. Novo fingerprint: ${updated.fingerprintSha256.take(16)}")
                    return@withContext updated
                }
            }
            Logger.i(context, "TLS", "Certificado existente encontrado. Fingerprint: ${current.fingerprintSha256.take(16)}")
            return@withContext current
        }

        // Room tem entidade mas PKCS12/cert AndroidKeyStore sumiu — tentar recuperar
        if (current != null) {
            Logger.w(context, "TLS", "Room tem certificado mas PKCS12/cert não disponível. Tentando recriar PKCS12...")
            ensureServerKeyStoreAvailable()
            if (cachedServerKeyStore != null) return@withContext current
        }

        // PKCS12 existe (carregado no init) mas Room foi limpo — recriar entidade Room
        if (cachedServerKeyStore != null) {
            try {
                val cert = cachedServerKeyStore!!.getCertificate(KEY_ALIAS) as? X509Certificate
                if (cert != null) {
                    val certSubject = cert.subjectX500Principal.name
                    val fingerprint = computeFingerprint(cert)
                    Logger.i(context, "TLS", "PKCS12 encontrado sem entidade Room. Recriando entidade para $certSubject...")
                    val settingsRepo = RepositoryProvider.getSettingsRepository(context)
                    val settings = settingsRepo.getSettingsSync()
                    val deviceUuid = settings?.myUuid ?: UUID.randomUUID().toString()
                    val entity = DeviceCertEntity(
                        deviceUuid = deviceUuid,
                        alias = KEY_ALIAS,
                        subjectCn = certSubject.removePrefix("CN=").takeWhile { it != ',' }.trim(),
                        fingerprintSha256 = fingerprint,
                        notBefore = cert.notBefore.time,
                        notAfter = cert.notAfter.time,
                        serialNumber = cert.serialNumber.toString(),
                        createdAt = System.currentTimeMillis(),
                        isCurrent = true
                    )
                    db.deviceCertDao().clearCurrentStatus()
                    db.deviceCertDao().insertCert(entity)
                    settingsRepo.updateMyCert(fingerprint, System.currentTimeMillis())
                    return@withContext entity
                }
            } catch (e: Exception) {
                Logger.w(context, "TLS", "Falha ao extrair cert do PKCS12: ${e.message}")
            }
        }

        Logger.i(context, "TLS", "Nenhum certificado encontrado. Gerando novo certificado auto-assinado...")
        return@withContext generateAndStoreSelfSignedCert()
    }

    private suspend fun ensureServerKeyStoreAvailable(): Boolean {
        if (cachedServerKeyStore != null) return false
        cachedServerKeyStore = loadKeyStoreFromFile()
        if (cachedServerKeyStore != null) return false

        Logger.w(context, "TLS", "PKCS12 em disco não encontrado. Tentando recriar a partir do AndroidKeyStore...")
        regeneratePkcs12FromAndroidKeyStore()
        return true
    }

    private suspend fun regeneratePkcs12FromAndroidKeyStore() {
        val password = "temporary-password"
        try {
            val cert = getMyCertificate()
            val key = androidKeyStore.getKey(KEY_ALIAS, null) as? java.security.PrivateKey
            if (cert != null && key != null) {
                val ks = KeyStore.getInstance("PKCS12")
                ks.load(null, null)
                ks.setKeyEntry(KEY_ALIAS, key, password.toCharArray(), arrayOf(cert))
                cachedServerKeyStore = ks
                saveKeyStoreToFile(ks)
                Logger.i(context, "TLS", "PKCS12 recriado com sucesso a partir do AndroidKeyStore.")
                return
            }
            Logger.w(context, "TLS", "Não foi possível extrair chave privada do AndroidKeyStore (hardware-backed?).")
        } catch (e: Exception) {
            Logger.w(context, "TLS", "Falha ao recriar PKCS12 do AndroidKeyStore: ${e.message}")
        }

        // Se não foi possível extrair a chave, gera um novo certificado (invalida pareamento)
        Logger.w(context, "TLS", "Gerando NOVO certificado — pareamento existente será invalidado.")
        androidKeyStore.deleteEntry(KEY_ALIAS)
        val file = java.io.File(context.filesDir, "lovyn-identity.p12")
        if (file.exists()) file.delete()
        cachedServerKeyStore = null
        // Marca cert atual como não-corrente no Room
        val db = DatabaseProvider.getDatabase(context)
        db.deviceCertDao().clearCurrentStatus()
        generateAndStoreSelfSignedCert()
    }

    private suspend fun generateAndStoreSelfSignedCert(): DeviceCertEntity = withContext(Dispatchers.IO) {
        val settingsRepo = RepositoryProvider.getSettingsRepository(context)
        val settings = settingsRepo.getSettingsSync()
        val deviceName = settings?.myName ?: "LovynDevice"
        val deviceUuid = settings?.myUuid ?: UUID.randomUUID().toString()

        val ktorKeyStore = buildKeyStore {
            certificate(KEY_ALIAS) {
                password = "temporary-password"
                keySizeInBits = 2048
                daysValid = 5L * 365
                subject = X500Principal("CN=$deviceName, OU=Lovyn, O=Lovyn, L=P2P, C=XX")
            }
        }

        cachedServerKeyStore = ktorKeyStore
        saveKeyStoreToFile(ktorKeyStore)

        val privateKey = ktorKeyStore.getKey(KEY_ALIAS, "temporary-password".toCharArray()) as PrivateKey
        val certificate = ktorKeyStore.getCertificate(KEY_ALIAS) as X509Certificate

        val fingerprint = computeFingerprint(certificate)
        Logger.i(context, "TLS", "Certificado gerado. CN=$deviceName, Fingerprint=${fingerprint.take(16)}, Validade=${certificate.notAfter}")

        // Tenta armazenar no AndroidKeyStore. Se falhar, o PKCS12 em disco ainda funciona.
        try {
            androidKeyStore.setKeyEntry(KEY_ALIAS, privateKey, null, arrayOf(certificate))
        } catch (e: Exception) {
            Logger.w(context, "TLS", "Falha ao armazenar chave no AndroidKeyStore: ${e.message}. Usando apenas PKCS12.")
        }

        val entity = DeviceCertEntity(
            deviceUuid = deviceUuid,
            alias = KEY_ALIAS,
            subjectCn = deviceName,
            fingerprintSha256 = fingerprint,
            notBefore = certificate.notBefore.time,
            notAfter = certificate.notAfter.time,
            serialNumber = certificate.serialNumber.toString(),
            createdAt = System.currentTimeMillis(),
            isCurrent = true
        )

        val db = DatabaseProvider.getDatabase(context)
        db.deviceCertDao().clearCurrentStatus()
        db.deviceCertDao().insertCert(entity)
        
        settingsRepo.updateMyCert(fingerprint, System.currentTimeMillis())

        entity
    }

    private fun saveKeyStoreToFile(keyStore: KeyStore) {
        try {
            val file = java.io.File(context.filesDir, "lovyn-identity.p12")
            file.outputStream().use { 
                keyStore.store(it, "temporary-password".toCharArray())
            }
            Logger.i(context, "TLS", "Keystore salvo no disco.")
        } catch (e: Exception) {
            Logger.w(context, "TLS", "Falha ao salvar keystore em disco: ${e.message}")
        }
    }

    private fun loadKeyStoreFromFile(): KeyStore? {
        return try {
            val file = java.io.File(context.filesDir, "lovyn-identity.p12")
            if (!file.exists()) return null
            val ks = KeyStore.getInstance("PKCS12")
            file.inputStream().use {
                ks.load(it, "temporary-password".toCharArray())
            }
            Logger.i(context, "TLS", "Keystore carregado do disco.")
            ks
        } catch (e: Exception) {
            Logger.w(context, "TLS", "Falha ao carregar keystore do disco: ${e.message}")
            null
        }
    }

    suspend fun storePartnerCert(pem: String, partnerUuid: String): PinnedPeerCertEntity = withContext(Dispatchers.IO) {
        val cert = importCertFromPem(pem)
        val fingerprint = computeFingerprint(cert)
        
        Logger.i(context, "TLS", "Armazenando certificado do parceiro. UUID=$partnerUuid, Fingerprint=${fingerprint.take(16)}")
        
        val entity = PinnedPeerCertEntity(
            partnerUuid = partnerUuid,
            fingerprintSha256 = fingerprint,
            pemBody = pem,
            subjectCn = cert.subjectX500Principal.name,
            pairedAt = System.currentTimeMillis()
        )

        val db = DatabaseProvider.getDatabase(context)
        db.pinnedPeerCertDao().insertPinnedCert(entity)
        
        val settingsRepo = RepositoryProvider.getSettingsRepository(context)
        settingsRepo.updatePartnerCert(fingerprint)
        
        entity
    }

    fun computeFingerprint(certificate: X509Certificate): String {
        val md = MessageDigest.getInstance("SHA-256")
        val der = certificate.encoded
        val hash = md.digest(der)
        return hash.joinToString("") { "%02x".format(it) }
    }

    fun exportCertToPem(certificate: X509Certificate): String {
        val base64 = Base64.encodeToString(certificate.encoded, Base64.NO_WRAP)
        return "-----BEGIN CERTIFICATE-----\n$base64\n-----END CERTIFICATE-----"
    }

    fun importCertFromPem(pem: String): X509Certificate {
        val cleanPem = pem.replace("-----BEGIN CERTIFICATE-----", "")
            .replace("-----END CERTIFICATE-----", "")
            .replace("\n", "")
            .replace("\r", "")
            .trim()
        val der = Base64.decode(cleanPem, Base64.DEFAULT)
        val cf = CertificateFactory.getInstance("X.509")
        return cf.generateCertificate(ByteArrayInputStream(der)) as X509Certificate
    }

    fun getMyCertificate(): X509Certificate? {
        return try {
            androidKeyStore.getCertificate(KEY_ALIAS) as? X509Certificate
        } catch (e: Exception) {
            null
        }
    }

    suspend fun rotateCert(): DeviceCertEntity = withContext(Dispatchers.IO) {
        Logger.i(context, "TLS", "Rotacionando certificado...")
        androidKeyStore.deleteEntry(KEY_ALIAS)
        val file = java.io.File(context.filesDir, "lovyn-identity.p12")
        if (file.exists()) file.delete()
        cachedServerKeyStore = null
        val entity = generateAndStoreSelfSignedCert()
        Logger.i(context, "TLS", "Certificado rotacionado. Novo fingerprint: ${entity.fingerprintSha256.take(16)}")
        entity
    }

    fun getSslKeyStore(password: String): KeyStore {
        cachedServerKeyStore?.let { 
            if (it.containsAlias(KEY_ALIAS)) return it
            Logger.w(context, "TLS", "Cached KeyStore missing alias. Invalidating cache.")
            cachedServerKeyStore = null
        }
        
        Logger.w(context, "TLS", "getSslKeyStore: cache vazio ou inválido. Tentando carregar/recriar...")
        
        val file = java.io.File(context.filesDir, "lovyn-identity.p12")
        if (file.exists()) {
            try {
                val ks = KeyStore.getInstance("PKCS12")
                file.inputStream().use {
                    ks.load(it, "temporary-password".toCharArray())
                }
                if (ks.containsAlias(KEY_ALIAS)) {
                    cachedServerKeyStore = ks
                    return ks
                }
                Logger.w(context, "TLS", "Arquivo PKCS12 existe mas não contém o alias $KEY_ALIAS")
            } catch (e: Exception) {
                Logger.e(context, "TLS", "Erro ao carregar PKCS12: ${e.message}")
            }
        }

        // Fallback final: Se chegamos aqui, o servidor vai crashar se retornarmos um KS vazio.
        // Tentamos carregar do AndroidKeyStore e converter para PKCS12 sincronamente como última esperança.
        return try {
            val ks = KeyStore.getInstance("PKCS12")
            ks.load(null, null)
            val cert = getMyCertificate()
            val key = androidKeyStore?.getKey(KEY_ALIAS, null) as? PrivateKey
            if (cert != null && key != null) {
                ks.setKeyEntry(KEY_ALIAS, key, "temporary-password".toCharArray(), arrayOf(cert))
                cachedServerKeyStore = ks
                ks
            } else {
                Logger.e(context, "TLS", "FALHA CRÍTICA: Não foi possível recuperar identidade para o servidor.")
                ks // Vai crashar o Ktor, mas logamos o erro antes
            }
        } catch (e: Exception) {
            val ks = KeyStore.getInstance("PKCS12")
            ks.load(null, null)
            ks
        }
    }

    suspend fun getTrustStore(): KeyStore = withContext(Dispatchers.IO) {
        val ks = KeyStore.getInstance("PKCS12")
        ks.load(null, null)
        val db = DatabaseProvider.getDatabase(context)
        val settings = RepositoryProvider.getSettingsRepository(context).getSettingsSync()
        if (settings?.partnerUuid != null) {
            val pinned = db.pinnedPeerCertDao().getPinnedCert(settings.partnerUuid)
            if (pinned != null && pinned.isTrusted) {
                val cert = importCertFromPem(pinned.pemBody)
                ks.setCertificateEntry(settings.partnerUuid, cert)
                Logger.i(context, "TLS", "TrustStore carregada com certificado do parceiro.")
            }
        }
        ks
    }

    fun handleCertMismatch(receivedFingerprint: String, expectedFingerprint: String) {
        Logger.e(context, "TLS", "MISMATCH de certificado! Recebido: ${receivedFingerprint.take(16)}, Esperado: ${expectedFingerprint.take(16)}")
        
        val settingsRepo = RepositoryProvider.getSettingsRepository(context)
        CoroutineScope(Dispatchers.IO).launch {
            val settings = settingsRepo.getSettingsSync()
            if (settings != null) {
                settingsRepo.updateSettings(settings.copy(
                    connectionStatus = "ERROR",
                    lastConnectionError = "Segurança: Certificado do parceiro mudou inesperadamente. É necessário refazer o pareamento."
                ))
            }
        }

        com.example.lovyn.notification.NotificationHelper(context).showSecurityNotification(
            "Alerta de Segurança",
            "O certificado do seu parceiro mudou. Por segurança, a conexão foi bloqueada. Refaça o pareamento."
        )
    }
}
