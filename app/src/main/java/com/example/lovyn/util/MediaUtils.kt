package com.example.lovyn.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

object MediaUtils {

    /**
     * Comprime uma imagem para Base64 usando WebP (Lossy) para reduzir tamanho em ~30%.
     * Também redimensiona para no máximo 1080p e corrige a orientação EXIF.
     */
    fun compressAndEncodeImage(context: Context, uri: Uri, maxWidth: Int = 1080, maxHeight: Int = 1920): String? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(inputStream, null, options)
            inputStream.close()

            var sampleSize = 1
            if (options.outWidth > maxWidth || options.outHeight > maxHeight) {
                val halfWidth = options.outWidth / 2
                val halfHeight = options.outHeight / 2
                while (halfWidth / sampleSize >= maxWidth && halfHeight / sampleSize >= maxHeight) {
                    sampleSize *= 2
                }
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val secondStream = context.contentResolver.openInputStream(uri) ?: return null
            var bitmap = BitmapFactory.decodeStream(secondStream, null, decodeOptions) ?: return null
            secondStream.close()

            // Corrigir Orientação
            bitmap = rotateImageIfRequired(context, bitmap, uri)

            val outputStream = ByteArrayOutputStream()
            // Migrado para WebP Lossy como solicitado no walkthrough
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, 80, outputStream)
            } else {
                @Suppress("DEPRECATION")
                bitmap.compress(Bitmap.CompressFormat.WEBP, 80, outputStream)
            }
            val bytes = outputStream.toByteArray()
            Base64.encodeToString(bytes, Base64.DEFAULT)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Gera uma miniatura (150x150px) em Base64 para visualização instantânea.
     * Suporta Imagens e Vídeos.
     */
    fun generateThumbnail(context: Context, uri: Uri): String? {
        return try {
            val contentResolver = context.contentResolver
            val mimeType = contentResolver.getType(uri) ?: ""
            
            val bitmap = if (mimeType.startsWith("video")) {
                val retriever = android.media.MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, uri)
                    // Get the frame at 1 second
                    val frame = retriever.getFrameAtTime(1000000, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    
                    // Fix video rotation
                    val rotation = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toInt() ?: 0
                    if (rotation != 0 && frame != null) {
                        rotateImage(frame, rotation.toFloat())
                    } else {
                        frame
                    }
                } catch (e: Exception) {
                    null
                } finally {
                    retriever.release()
                }
            } else {
                val inputStream = contentResolver.openInputStream(uri) ?: return null
                val b = BitmapFactory.decodeStream(inputStream)
                inputStream.close()
                b?.let { rotateImageIfRequired(context, it, uri) }
            }

            if (bitmap == null) return null

            // Redimensiona para miniatura padrão (150px para melhor visualização que 50px)
            val thumbnail = if (bitmap.width > 150 || bitmap.height > 150) {
                val scale = Math.min(150f / bitmap.width, 150f / bitmap.height)
                Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
            } else {
                bitmap
            }
            
            val outputStream = ByteArrayOutputStream()
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                thumbnail.compress(Bitmap.CompressFormat.WEBP_LOSSY, 60, outputStream)
            } else {
                @Suppress("DEPRECATION")
                thumbnail.compress(Bitmap.CompressFormat.WEBP, 60, outputStream)
            }
            Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            null
        }
    }

    private fun rotateImageIfRequired(context: Context, img: Bitmap, selectedImage: Uri): Bitmap {
        return try {
            val input: InputStream? = context.contentResolver.openInputStream(selectedImage)
            val ei = input?.use { ExifInterface(it) } ?: return img
            val orientation = ei.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)

            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> rotateImage(img, 90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> rotateImage(img, 180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> rotateImage(img, 270f)
                else -> img
            }
        } catch (e: Exception) {
            img
        }
    }

    private fun rotateImage(img: Bitmap, degree: Float): Bitmap {
        val matrix = Matrix()
        matrix.postRotate(degree)
        val rotatedImg = Bitmap.createBitmap(img, 0, 0, img.width, img.height, matrix, true)
        img.recycle()
        return rotatedImg
    }

    /**
     * Retorna a resolução (Width x Height) de uma mídia.
     */
    fun getMediaResolution(context: Context, uri: Uri): Pair<Int, Int>? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(inputStream, null, options)
            inputStream.close()
            Pair(options.outWidth, options.outHeight)
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Retorna o tamanho do arquivo em bytes.
     */
    fun getFileSize(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use {
                it.length
            } ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    /**
     * Formata o tamanho do arquivo para leitura humana (KB, MB).
     */
    fun formatFileSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        val digitGroups = (Math.log10(size.toDouble()) / Math.log10(1024.0)).toInt()
        return java.text.DecimalFormat("#,##0.#").format(size / Math.pow(1024.0, digitGroups.toDouble())) + " " + units[digitGroups]
    }

    /**
     * Comprime uma foto de perfil para um tamanho reduzido (square crop) em Base64.
     * Corrige a orientação EXIF e corta para quadrado para evitar distorção.
     */
    fun processAndCompressProfilePhoto(path: String, size: Int = 256): String? {
        return try {
            val file = File(path)
            if (!file.exists()) return null

            val exifInterface = ExifInterface(path)
            val orientation = exifInterface.getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )

            val bitmap = BitmapFactory.decodeFile(path) ?: return null

            // Rotate based on EXIF
            val rotatedBitmap = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> rotateImage(bitmap, 90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> rotateImage(bitmap, 180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> rotateImage(bitmap, 270f)
                else -> bitmap
            }

            // Square Crop
            val minDim = minOf(rotatedBitmap.width, rotatedBitmap.height)
            val croppedBitmap = Bitmap.createBitmap(
                rotatedBitmap,
                (rotatedBitmap.width - minDim) / 2,
                (rotatedBitmap.height - minDim) / 2,
                minDim,
                minDim
            )

            // Resize to standard size
            val resizedBitmap = Bitmap.createScaledBitmap(croppedBitmap, size, size, true)

            val outputStream = ByteArrayOutputStream()
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
            
            Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Comprime uma foto de perfil para um tamanho reduzido (128x128) em Base64.
     * @deprecated Use processAndCompressProfilePhoto para melhor qualidade e orientação.
     */
    fun compressProfilePhoto(path: String): String? {
        return processAndCompressProfilePhoto(path, 128)
    }
}
