package com.example.lovyn.util

import android.content.Context
import androidx.security.crypto.EncryptedFile
import androidx.security.crypto.MasterKeys
import java.io.File
import java.io.InputStream
import java.io.OutputStream

object MediaEncryptionManager {

    private fun getMasterKeyAlias(): String {
        return MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
    }

    fun encryptFile(context: Context, inputFile: File, outputFile: File) {
        val encryptedFile = EncryptedFile.Builder(
            outputFile,
            context,
            getMasterKeyAlias(),
            EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
        ).build()

        inputFile.inputStream().use { input ->
            encryptedFile.openFileOutput().use { output ->
                input.copyTo(output)
            }
        }
    }

    fun decryptFile(context: Context, encryptedFile: File, outputFile: File) {
        val encFile = EncryptedFile.Builder(
            encryptedFile,
            context,
            getMasterKeyAlias(),
            EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
        ).build()

        encFile.openFileInput().use { input ->
            outputFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
    }

    fun getEncryptingOutputStream(context: Context, outputFile: File): OutputStream {
        return EncryptedFile.Builder(
            outputFile,
            context,
            getMasterKeyAlias(),
            EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
        ).build().openFileOutput()
    }

    fun getDecryptingInputStream(context: Context, encryptedFile: File): InputStream {
        return EncryptedFile.Builder(
            encryptedFile,
            context,
            getMasterKeyAlias(),
            EncryptedFile.FileEncryptionScheme.AES256_GCM_HKDF_4KB
        ).build().openFileInput()
    }
}
