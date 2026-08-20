package com.example.lovyn.util

import android.content.Context
import android.net.Uri
import com.example.lovyn.data.repository.RepositoryProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object BackupManager {
    private const val BACKUP_FILE_NAME = "lovyn_backup.lovynbak"

    suspend fun createBackup(context: Context): File? = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath("lovyn-db")
        val mediaDir = File(context.filesDir, "media")
        val backupFile = File(context.cacheDir, BACKUP_FILE_NAME)

        try {
            RepositoryProvider.checkpointDatabase(context)

            ZipOutputStream(BufferedOutputStream(FileOutputStream(backupFile))).use { out ->
                // 1. Backup Database
                if (dbFile.exists()) {
                    addToZip(out, dbFile, "lovyn-db")
                    // Backup WAL and SHM files ONLY if they have data (usually WAL is the important one)
                    val walFile = File(dbFile.path + "-wal")
                    if (walFile.exists()) addToZip(out, walFile, "lovyn-db-wal")
                    val shmFile = File(dbFile.path + "-shm")
                    if (shmFile.exists()) addToZip(out, shmFile, "lovyn-db-shm")
                }

                // 2. Backup Media
                if (mediaDir.exists()) {
                    mediaDir.listFiles()?.forEach { file ->
                        if (file.isFile) {
                            addToZip(out, file, "media/${file.name}")
                        }
                    }
                }
            }
            backupFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun addToZip(out: ZipOutputStream, file: File, entryName: String) {
        val data = ByteArray(1024)
        FileInputStream(file).use { fi ->
            BufferedInputStream(fi).use { origin ->
                val entry = ZipEntry(entryName)
                out.putNextEntry(entry)
                var count: Int
                while (origin.read(data, 0, 1024).also { count = it } != -1) {
                    out.write(data, 0, count)
                }
            }
        }
    }

    suspend fun restoreBackup(context: Context, backupUri: Uri): Boolean = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath("lovyn-db")
        val mediaDir = File(context.filesDir, "media")

        try {
            RepositoryProvider.closeDatabase(context)
            
            // Delete current files to avoid corruption if the backup is partial
            if (dbFile.exists()) dbFile.delete()
            File(dbFile.path + "-wal").delete()
            File(dbFile.path + "-shm").delete()

            context.contentResolver.openInputStream(backupUri)?.use { inputStream ->
                ZipInputStream(BufferedInputStream(inputStream)).use { zin ->
                    var entry: ZipEntry?
                    while (zin.nextEntry.also { entry = it } != null) {
                        val fileName = entry!!.name
                        if (fileName.startsWith("media/")) {
                            if (!mediaDir.exists()) mediaDir.mkdirs()
                            val destFile = File(mediaDir, fileName.substringAfter("media/"))
                            extractFile(zin, destFile)
                        } else if (fileName == "lovyn-db") {
                            extractFile(zin, dbFile)
                        } else if (fileName == "lovyn-db-wal") {
                            extractFile(zin, File(dbFile.path + "-wal"))
                        } else if (fileName == "lovyn-db-shm") {
                            extractFile(zin, File(dbFile.path + "-shm"))
                        }
                    }
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    private fun extractFile(zin: ZipInputStream, destFile: File) {
        val data = ByteArray(1024)
        FileOutputStream(destFile).use { fos ->
            BufferedOutputStream(fos).use { dest ->
                var count: Int
                while (zin.read(data, 0, 1024).also { count = it } != -1) {
                    dest.write(data, 0, count)
                }
            }
        }
    }
}
