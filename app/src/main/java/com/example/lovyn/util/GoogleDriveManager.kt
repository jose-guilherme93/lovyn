package com.example.lovyn.util

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.google.api.client.extensions.android.http.AndroidHttp
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.googleapis.extensions.android.gms.auth.UserRecoverableAuthIOException
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.drive.Drive
import com.google.api.services.drive.DriveScopes
import com.google.api.services.drive.model.File
import com.google.api.client.http.FileContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Collections

object GoogleDriveManager {

    fun getSignInIntent(context: Context): Intent {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope(DriveScopes.DRIVE_APPDATA))
            .build()
        return GoogleSignIn.getClient(context, gso).signInIntent
    }

    private fun getDriveService(context: Context, account: GoogleSignInAccount): Drive {
        val credential = GoogleAccountCredential.usingOAuth2(
            context, Collections.singleton(DriveScopes.DRIVE_APPDATA)
        )
        credential.selectedAccount = account.account

        return Drive.Builder(
            AndroidHttp.newCompatibleTransport(),
            GsonFactory.getDefaultInstance(),
            credential
        ).setApplicationName("Lovyn").build()
    }

    suspend fun uploadBackup(context: Context, backupFile: java.io.File): Boolean = withContext(Dispatchers.IO) {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: return@withContext false
        val service = getDriveService(context, account)

        val fileMetadata = File().apply {
            name = "lovyn_backup.lovynbak"
            parents = Collections.singletonList("appDataFolder")
        }
        val mediaContent = FileContent("application/octet-stream", backupFile)

        try {
            // Find existing backup to update
            val existingFiles = service.files().list()
                .setSpaces("appDataFolder")
                .setQ("name = 'lovyn_backup.lovynbak'")
                .execute()

            if (existingFiles.files != null && existingFiles.files.isNotEmpty()) {
                val existingFileId = existingFiles.files[0].id
                service.files().update(existingFileId, null, mediaContent).execute()
            } else {
                service.files().create(fileMetadata, mediaContent).execute()
            }
            true
        } catch (e: UserRecoverableAuthIOException) {
            // Intent para resolver erro de autorização
            e.printStackTrace()
            false
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun downloadLatestBackup(context: Context, targetFile: java.io.File): Boolean = withContext(Dispatchers.IO) {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: return@withContext false
        val service = getDriveService(context, account)

        try {
            val existingFiles = service.files().list()
                .setSpaces("appDataFolder")
                .setQ("name = 'lovyn_backup.lovynbak'")
                .execute()

            if (existingFiles.files.isNotEmpty()) {
                val fileId = existingFiles.files[0].id
                java.io.FileOutputStream(targetFile).use { outputStream ->
                    service.files().get(fileId).executeMediaAndDownloadTo(outputStream)
                }
                true
            } else {
                false
            }
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
