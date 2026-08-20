package com.example.lovyn.util

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object MediaOptimizer {

    private const val MAX_IMAGE_DIMENSION = 1920
    private const val WEBP_QUALITY = 85
    private const val MIN_IMAGE_SIZE_BYTES = 100 * 1024L // 100KB
    private const val MIN_VIDEO_SIZE_BYTES = 500 * 1024L // 500KB

    data class OptimizationResult(
        val optimizedFile: File,
        val originalSizeBytes: Long,
        val compressedSizeBytes: Long
    )

    suspend fun shouldCompressImage(file: File): Boolean {
        return withContext(Dispatchers.IO) {
            file.length() > MIN_IMAGE_SIZE_BYTES
        }
    }

    suspend fun shouldCompressVideo(file: File): Boolean {
        return withContext(Dispatchers.IO) {
            file.length() > MIN_VIDEO_SIZE_BYTES
        }
    }

    suspend fun optimizeImage(
        context: Context,
        inputUri: Uri,
        outputFile: File
    ): OptimizationResult? {
        return withContext(Dispatchers.IO) {
            try {
                val originalSize = context.contentResolver.openInputStream(inputUri)?.use { it.available().toLong() } ?: return@withContext null

                val options = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                context.contentResolver.openInputStream(inputUri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, options)
                }

                val scaleFactor = calculateInSampleSize(options, MAX_IMAGE_DIMENSION, MAX_IMAGE_DIMENSION)
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = scaleFactor
                }
                val bitmap = context.contentResolver.openInputStream(inputUri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, decodeOptions)
                } ?: return@withContext null

                val outputStream = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, WEBP_QUALITY, outputStream)
                val compressedBytes = outputStream.toByteArray()

                FileOutputStream(outputFile).use { it.write(compressedBytes) }
                bitmap.recycle()

                OptimizationResult(
                    optimizedFile = outputFile,
                    originalSizeBytes = originalSize,
                    compressedSizeBytes = compressedBytes.size.toLong()
                )
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    suspend fun optimizeImageBytes(
        context: Context,
        inputBytes: ByteArray,
        outputFile: File
    ): OptimizationResult? {
        return withContext(Dispatchers.IO) {
            try {
                val originalSize = inputBytes.size.toLong()

                val options = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size, options)

                val scaleFactor = calculateInSampleSize(options, MAX_IMAGE_DIMENSION, MAX_IMAGE_DIMENSION)
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = scaleFactor
                }
                val bitmap = BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size, decodeOptions)
                    ?: return@withContext null

                val outputStream = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, WEBP_QUALITY, outputStream)
                val compressedBytes = outputStream.toByteArray()

                FileOutputStream(outputFile).use { it.write(compressedBytes) }
                bitmap.recycle()

                OptimizationResult(
                    optimizedFile = outputFile,
                    originalSizeBytes = originalSize,
                    compressedSizeBytes = compressedBytes.size.toLong()
                )
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    suspend fun optimizeVideo(
        context: Context,
        inputUri: Uri,
        outputFile: File
    ): OptimizationResult? {
        return withContext(Dispatchers.IO) {
            try {
                val originalSize = context.contentResolver.openInputStream(inputUri)?.use { it.available().toLong() } ?: return@withContext null

                context.contentResolver.openInputStream(inputUri)?.use { input ->
                    FileOutputStream(outputFile).use { output ->
                        input.copyTo(output)
                    }
                }

                OptimizationResult(
                    optimizedFile = outputFile,
                    originalSizeBytes = originalSize,
                    compressedSizeBytes = outputFile.length()
                )
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val (height: Int, width: Int) = options.outHeight to options.outWidth
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
