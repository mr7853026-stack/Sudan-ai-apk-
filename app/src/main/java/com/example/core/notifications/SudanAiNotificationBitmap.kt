package com.example.core.notifications

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import java.lang.ref.SoftReference

object SudanAiNotificationBitmap {
    private const val COLOR_MATTE_BLACK = 0xFF080808.toInt()
    private const val COLOR_EMERALD = 0xFF00C853.toInt()
    private const val COLOR_EMERALD_GLOW = 0xFF00E676.toInt()
    private const val COLOR_EMERALD_SOFT = 0xFF69F0AE.toInt()

    @Volatile
    private var cachedLogoRef: SoftReference<Bitmap>? = null

    fun getBrandLogoBitmap(): Bitmap {
        val existing = cachedLogoRef?.get()
        if (existing != null && !existing.isRecycled) {
            return existing
        }
        val rendered = renderBrandLogoBitmap()
        cachedLogoRef = SoftReference(rendered)
        return rendered
    }

    private fun renderBrandLogoBitmap(sizePx: Int = 192): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val center = sizePx / 2f

        // Matte black rounded square base (#080808)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MATTE_BLACK
            style = Paint.Style.FILL
        }
        val bounds = RectF(4f, 4f, sizePx - 4f, sizePx - 4f)
        canvas.drawRoundRect(bounds, 44f, 44f, bgPaint)

        // Subtle emerald glow halo inside logo
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                center,
                center * 0.88f,
                sizePx * 0.45f,
                intArrayOf(0x4500C853, 0x1500C853, Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(center, center * 0.88f, sizePx * 0.45f, glowPaint)

        // Glowing Emerald Green (#00C853) outer frame
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_EMERALD
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        canvas.drawRoundRect(bounds, 44f, 44f, borderPaint)

        // Bold "S" monogram
        val sPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_EMERALD_GLOW
            textSize = sizePx * 0.46f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(10f, 0f, 0f, COLOR_EMERALD)
        }
        canvas.drawText("S", center, sizePx * 0.56f, sPaint)

        // Neural spark dot near top-right of 'S'
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_EMERALD_SOFT
            style = Paint.Style.FILL
        }
        canvas.drawCircle(sizePx * 0.71f, sizePx * 0.25f, 7f, dotPaint)

        // Crisp "Sudan AI" brand label beneath the 'S'
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF2FDF6.toInt()
            textSize = sizePx * 0.145f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.04f
        }
        canvas.drawText("Sudan AI", center, sizePx * 0.80f, textPaint)

        return bitmap
    }
}
