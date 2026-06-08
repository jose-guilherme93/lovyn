package com.example.lovyn.util

import android.content.Context
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Base64
import java.io.File

object MapUtils {

    fun getMarkerIcon(context: Context, photoPath: String?, photoBase64: String?, borderColor: Int): Drawable {
        val bitmap = when {
            !photoPath.isNullOrBlank() -> {
                val file = File(photoPath)
                if (file.exists()) {
                    BitmapFactory.decodeFile(photoPath)
                } else null
            }
            !photoBase64.isNullOrBlank() -> {
                try {
                    val bytes = Base64.decode(photoBase64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                } catch (e: Exception) {
                    null
                }
            }
            else -> null
        }

        val finalBitmap = createCircularMarkerBitmap(context, bitmap, borderColor)
        return BitmapDrawable(context.resources, finalBitmap)
    }

    private fun createCircularMarkerBitmap(context: Context, source: Bitmap?, borderColor: Int): Bitmap {
        val size = 120 // Tamanho do marcador em pixels
        val borderSize = 8f
        val output = Bitmap.createBitmap(size, size + 20, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = Rect(0, 0, size, size)
        val rectF = RectF(rect)

        // Desenhar a sombra/pin embaixo
        val path = Path()
        path.moveTo(size / 2f - 20f, size - 10f)
        path.lineTo(size / 2f, size + 15f)
        path.lineTo(size / 2f + 20f, size - 10f)
        path.close()
        paint.color = borderColor
        canvas.drawPath(path, paint)

        // Desenhar borda circular
        paint.color = borderColor
        canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)

        // Desenhar a foto (ou placeholder)
        if (source != null) {
            val shader = BitmapShader(
                Bitmap.createScaledBitmap(source, size, size, false),
                Shader.TileMode.CLAMP,
                Shader.TileMode.CLAMP
            )
            paint.shader = shader
            canvas.drawCircle(size / 2f, size / 2f, size / 2f - borderSize, paint)
            paint.shader = null
        } else {
            paint.color = Color.LTGRAY
            canvas.drawCircle(size / 2f, size / 2f, size / 2f - borderSize, paint)
            
            // Desenhar um ícone de "pessoa" simples como placeholder
            paint.color = Color.WHITE
            canvas.drawCircle(size / 2f, size / 3.5f, size / 6f, paint)
            canvas.drawArc(
                size / 4f, size / 2f, size * 0.75f, size.toFloat(),
                180f, 180f, true, paint
            )
        }

        return output
    }
}
