package com.example.lovyn.util

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Base64
import android.view.animation.LinearInterpolator
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File

object MapUtils {

    /**
     * Animates a marker from its current position to a new position.
     */
    fun animateMarker(mapView: MapView, marker: Marker, newPosition: GeoPoint, duration: Long = 1000) {
        val startPosition = marker.position
        val startLat = startPosition.latitude
        val startLon = startPosition.longitude
        val endLat = newPosition.latitude
        val endLon = newPosition.longitude

        val animator = ValueAnimator.ofFloat(0f, 1f)
        animator.duration = duration
        animator.interpolator = LinearInterpolator()
        animator.addUpdateListener { animation ->
            val fraction = animation.animatedValue as Float
            val lat = startLat + (endLat - startLat) * fraction
            val lon = startLon + (endLon - startLon) * fraction
            marker.position = GeoPoint(lat, lon)
            mapView.invalidate()
        }
        animator.start()
    }

    fun getMarkerIcon(context: Context, photoPath: String?, photoBase64: String?, borderColor: Int, isStale: Boolean = false): Drawable {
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

        val finalBitmap = createCircularMarkerBitmap(context, bitmap, borderColor, isStale)
        return BitmapDrawable(context.resources, finalBitmap)
    }

    private fun createCircularMarkerBitmap(context: Context, source: Bitmap?, borderColor: Int, isStale: Boolean = false): Bitmap {
        val size = 180 // Increased size (was 120)
        val borderSize = 10f
        val pointerSize = 40f
        val output = Bitmap.createBitmap(size, (size + pointerSize).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Apply grayscale filter if stale
        if (isStale) {
            val cm = ColorMatrix()
            cm.setSaturation(0f)
            paint.colorFilter = ColorMatrixColorFilter(cm)
        }
        
        // Desenhar a sombra do pin embaixo
        val shadowPath = Path()
        shadowPath.moveTo(size / 2f - 35f, size - 15f)
        shadowPath.lineTo(size / 2f, size + pointerSize - 5f)
        shadowPath.lineTo(size / 2f + 35f, size - 15f)
        shadowPath.close()
        paint.color = Color.parseColor("#40000000")
        canvas.drawPath(shadowPath, paint)

        // Desenhar a ponta do pin (droplet/ponteiro)
        val path = Path()
        path.moveTo(size / 2f - 30f, size - 15f)
        path.lineTo(size / 2f, size + pointerSize)
        path.lineTo(size / 2f + 30f, size - 15f)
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
            canvas.drawCircle(size / 2f, size / 3.5f, size / 5.5f, paint)
            canvas.drawArc(
                size / 3.5f, size / 1.8f, size * 0.72f, size * 0.9f,
                180f, 180f, true, paint
            )
        }

        // Borda branca fina interna para destaque
        paint.apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - borderSize / 2, paint)

        return output
    }

    fun getDistanceLabelIcon(context: Context, distanceKm: Double): Drawable {
        val text = if (distanceKm < 1.0) {
            String.format("%.0f m", distanceKm * 1000)
        } else {
            String.format("%.1f km", distanceKm)
        }
        
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 48f // Increased size
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        
        val bounds = Rect()
        paint.getTextBounds(text, 0, text.length, bounds)
        
        val horizontalPadding = 32
        val verticalPadding = 20
        val width = bounds.width() + horizontalPadding * 2
        val height = bounds.height() + verticalPadding * 2
        
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C2185B") // Darker Pink for better contrast
            style = Paint.Style.FILL
        }
        
        val rectF = RectF(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawRoundRect(rectF, 24f, 24f, bgPaint)
        
        // Borda mais grossa
        bgPaint.apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRoundRect(rectF, 24f, 24f, bgPaint)
        
        canvas.drawText(text, width / 2f, height / 2f + bounds.height() / 2f - 4f, paint)
        
        return BitmapDrawable(context.resources, bitmap)
    }

    /**
     * Creates a simple static map bitmap for the widget.
     * Since we don't have a static API key, we'll try to use a placeholder 
     * or a very simplified rendering of the relationship.
     */
    fun getWidgetMapBitmap(context: Context, myLat: Double, myLon: Double, partnerLat: Double, partnerLon: Double, partnerPhotoPath: String?): Bitmap {
        val width = 600
        val height = 400
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        
        // Background - Light gray map-like
        canvas.drawColor(Color.parseColor("#F5F5F5"))
        
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        
        // Draw some "streets" (abstract)
        paint.color = Color.WHITE
        paint.strokeWidth = 20f
        for (i in 0..5) {
            canvas.drawLine(0f, (i * 100).toFloat(), width.toFloat(), (i * 100 + 30).toFloat(), paint)
            canvas.drawLine((i * 120).toFloat(), 0f, (i * 120 - 40).toFloat(), height.toFloat(), paint)
        }
        
        // Simple map scale/center logic (normalized 0..1)
        val minLat = minOf(myLat, partnerLat) - 0.01
        val maxLat = maxOf(myLat, partnerLat) + 0.01
        val minLon = minOf(myLon, partnerLon) - 0.01
        val maxLon = maxOf(myLon, partnerLon) + 0.01
        
        fun toX(lon: Double) = ((lon - minLon) / (maxLon - minLon) * width).toFloat()
        fun toY(lat: Double) = (height - (lat - minLat) / (maxLat - minLat) * height).toFloat()
        
        val myX = toX(myLon)
        val myY = toY(myLat)
        val pX = toX(partnerLon)
        val pY = toY(partnerLat)
        
        // Connection Line
        paint.color = Color.parseColor("#FF85A1")
        paint.strokeWidth = 6f
        paint.pathEffect = DashPathEffect(floatArrayOf(20f, 10f), 0f)
        canvas.drawLine(myX, myY, pX, pY, paint)
        paint.pathEffect = null
        
        // My Marker (Small Pink Dot)
        paint.color = Color.parseColor("#FF85A1")
        canvas.drawCircle(myX, myY, 15f, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(myX, myY, 8f, paint)
        
        // Partner Marker (Simplified Version of getMarkerIcon)
        val partnerIconSize = 100
        val partnerBitmap = partnerPhotoPath?.let { BitmapFactory.decodeFile(it) }
        val marker = createCircularMarkerBitmap(context, partnerBitmap, Color.parseColor("#B8E0FF"))
        val scaledMarker = Bitmap.createScaledBitmap(marker, partnerIconSize, (partnerIconSize * 1.2).toInt(), true)
        
        canvas.drawBitmap(scaledMarker, pX - partnerIconSize / 2, pY - partnerIconSize, null)
        
        return bitmap
    }

    fun getPlaceMarkerIcon(context: Context, emoji: String): Drawable {
        val size = 80
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 50f
            textAlign = Paint.Align.CENTER
        }
        
        // Background circle
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
            setShadowLayer(5f, 0f, 2f, Color.parseColor("#40000000"))
        }
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 5f, bgPaint)
        
        val fontMetrics = paint.fontMetrics
        val y = (size / 2f) - (fontMetrics.ascent + fontMetrics.descent) / 2f
        canvas.drawText(emoji, size / 2f, y, paint)
        
        return BitmapDrawable(context.resources, bitmap)
    }
}
