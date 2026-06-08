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
     * Comprime uma imagem para Base64 com qualidade visualmente sem perda (JPEG 85%).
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
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
            val bytes = outputStream.toByteArray()
            Base64.encodeToString(bytes, Base64.DEFAULT)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun rotateImageIfRequired(context: Context, img: Bitmap, selectedImage: Uri): Bitmap {
        val input: InputStream? = context.contentResolver.openInputStream(selectedImage)
        val ei: ExifInterface = if (android.os.Build.VERSION.SDK_INT >= 24) {
            ExifInterface(input!!)
        } else {
            ExifInterface(selectedImage.path!!)
        }
        val orientation = ei.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        input?.close()

        return when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> rotateImage(img, 90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> rotateImage(img, 180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> rotateImage(img, 270f)
            else -> img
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
     * Comprime uma foto de perfil para um tamanho reduzido (128x128) em Base64.
     */
    fun compressProfilePhoto(path: String): String? {
        return try {
            val file = File(path)
            if (!file.exists()) return null
            
            val bitmap = BitmapFactory.decodeFile(path) ?: return null
            val resized = Bitmap.createScaledBitmap(bitmap, 128, 128, true)
            val outputStream = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
            Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
