package com.example.lovyn.util

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Gerencia as figurinhas locais armazenadas em filesDir/stickers/.
 * Sem banco de dados — apenas operações de arquivo simples.
 */
object StickerManager {

    private const val STICKERS_DIR = "stickers"

    fun isSupportedStickerExtension(extension: String?): Boolean {
        return extension?.lowercase()?.let { it == "webp" || it == "png" || it == "gif" } == true
    }

    /** Retorna (e cria, se necessário) a pasta de figurinhas do app. */
    fun getStickersDir(context: Context): File {
        val dir = File(context.filesDir, STICKERS_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /** Lista todos os arquivos de figurinha ordenados por data de modificação (mais recente primeiro). */
    fun listStickers(context: Context): List<File> {
        return getStickersDir(context)
            .listFiles { file -> file.isFile && isSupportedStickerExtension(file.extension) }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    /**
     * Importa uma ou mais figurinhas de URIs externos para a pasta de figurinhas.
     * Deve ser chamado em Dispatchers.IO.
     * @return Lista de arquivos copiados com sucesso.
     */
    suspend fun importStickers(context: Context, uris: List<Uri>): List<File> = withContext(Dispatchers.IO) {
        val dir = getStickersDir(context)
        val imported = mutableListOf<File>()
        uris.forEach { uri ->
            try {
                // Derivar nome único a partir do URI ou timestamp
                val ext = context.contentResolver.getType(uri)
                    ?.substringAfterLast("/")
                    ?.let { if (isSupportedStickerExtension(it)) it else "webp" }
                    ?: "webp"
                val fileName = "sticker_${System.currentTimeMillis()}_${uri.hashCode()}.$ext"
                val dest = File(dir, fileName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                if (dest.exists() && dest.length() > 0) imported.add(dest)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        imported
    }

    /** Deleta uma figurinha local. */
    fun deleteSticker(file: File): Boolean {
        return try {
            file.delete()
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Importa todas as figurinhas de uma pasta selecionada via SAF (ACTION_OPEN_DOCUMENT_TREE).
     * Deve ser chamado em Dispatchers.IO.
     */
    suspend fun importFromFolder(context: Context, treeUri: android.net.Uri): Int = withContext(Dispatchers.IO) {
        val dir = getStickersDir(context)
        var count = 0
        try {
            val root = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, treeUri)
            root?.listFiles()?.forEach { doc ->
                if (doc.isFile && (doc.name?.substringAfterLast('.', "")?.let { isSupportedStickerExtension(it) } == true)) {
                    val dest = File(dir, "sticker_wa_${System.currentTimeMillis()}_${doc.name}")
                    context.contentResolver.openInputStream(doc.uri)?.use { input ->
                        dest.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (dest.exists() && dest.length() > 0) count++
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        count
    }
}
