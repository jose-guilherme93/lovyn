package com.example.lovyn.util

import android.net.Uri

object PairingLinkBuilder {
    private const val SCHEME = "lovyn"
    private const val HOST = "pair"
    private const val PARAM_ADDR = "addr"
    private const val PARAM_NAME = "name"
    private const val PARAM_FINGERPRINT = "fp"

    fun buildUri(code: String, addr: String, name: String, fingerprint: String? = null): String {
        val builder = Uri.Builder()
            .scheme(SCHEME)
            .authority(HOST)
            .appendPath(code)
            .appendQueryParameter(PARAM_ADDR, addr)
            .appendQueryParameter(PARAM_NAME, name)
        
        fingerprint?.let {
            builder.appendQueryParameter(PARAM_FINGERPRINT, it)
        }
        
        return builder.build().toString()
    }

    fun parseUri(uriString: String): PairingInfo? {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme != SCHEME || uri.host != HOST) return null
            
            val code = uri.pathSegments.firstOrNull() ?: return null
            val addr = uri.getQueryParameter(PARAM_ADDR) ?: return null
            val name = uri.getQueryParameter(PARAM_NAME) ?: return null
            val fingerprint = uri.getQueryParameter(PARAM_FINGERPRINT)
            
            PairingInfo(code, addr, name, fingerprint)
        } catch (e: Exception) {
            null
        }
    }

    data class PairingInfo(
        val code: String,
        val addr: String,
        val name: String,
        val fingerprint: String? = null
    )
}
