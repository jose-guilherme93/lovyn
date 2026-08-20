package com.example.lovyn.network

import android.content.Context
import com.example.lovyn.data.model.*
import com.example.lovyn.data.repository.RepositoryProvider
import io.ktor.client.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.json.Json

open class CallSignalingManager(private val context: Context) {
    private val httpClient by lazy { HttpClientProvider.getClient(context) }

    private suspend fun getPartnerAddress(): String? {
        val settings = RepositoryProvider.getSettingsRepository(context).getSettingsSync()
        return settings?.partnerAddress?.takeIf { it.isNotBlank() } ?: settings?.partnerIp?.takeIf { it.isNotBlank() }
    }

    private suspend fun getPairingToken(): String? {
        return RepositoryProvider.getSettingsRepository(context).getSettingsSync()?.pairingToken
    }

    open suspend fun sendOffer(offer: CallOffer): Boolean = try {
        val address = getPartnerAddress() ?: return false
        val token = getPairingToken() ?: return false
        httpClient.post("https://$address:8443/call/offer") {
            header("X-Pairing-Token", token)
            contentType(ContentType.Application.Json)
            setBody(offer)
        }.status == HttpStatusCode.OK
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }

    open suspend fun sendAnswer(answer: CallAnswer): Boolean = try {
        val address = getPartnerAddress() ?: return false
        val token = getPairingToken() ?: return false
        httpClient.post("https://$address:8443/call/answer") {
            header("X-Pairing-Token", token)
            contentType(ContentType.Application.Json)
            setBody(answer)
        }.status == HttpStatusCode.OK
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }

    open suspend fun sendIceCandidate(candidate: IceCandidateMessage): Boolean = try {
        val address = getPartnerAddress() ?: return false
        val token = getPairingToken() ?: return false
        httpClient.post("https://$address:8443/call/ice_candidate") {
            header("X-Pairing-Token", token)
            contentType(ContentType.Application.Json)
            setBody(candidate)
        }.status == HttpStatusCode.OK
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }

    open suspend fun sendHangup(hangup: CallHangup): Boolean = try {
        val address = getPartnerAddress() ?: return false
        val token = getPairingToken() ?: return false
        httpClient.post("https://$address:8443/call/hangup") {
            header("X-Pairing-Token", token)
            contentType(ContentType.Application.Json)
            setBody(hangup)
        }.status == HttpStatusCode.OK
    } catch (e: Exception) {
        e.printStackTrace()
        false
    }
}
