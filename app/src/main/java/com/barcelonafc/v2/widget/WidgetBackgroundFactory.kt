package com.barcelonafc.v2.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.barcelonafc.v2.data.WidgetTint

/**
 * Generates crisp anti-aliased 3D frosted-glass card bitmaps at runtime so the user's
 * in-app Opacity slider & Tint picker update real Android home-screen widgets instantly.
 */
object WidgetBackgroundFactory {

    fun createGlassCardBitmap(
        widthPx: Int,
        heightPx: Int,
        cornerPx: Float,
        opacityPercent: Int,
        tint: WidgetTint
    ): Bitmap {
        val w = widthPx.coerceAtLeast(120)
        val h = heightPx.coerceAtLeast(60)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val alpha = ((opacityPercent.coerceIn(20, 85) / 100f) * 255f).toInt().coerceIn(45, 225)
        val shadowPadBottom = 10f
        val shadowPadX = 3f
        val cardRect = RectF(shadowPadX, 2f, w - shadowPadX, h - shadowPadBottom)

        // 1. Soft 3D offset drop shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((alpha * 0.45f).toInt().coerceIn(20, 120), 0, 0, 0)
        }
        val shadowRect = RectF(cardRect.left + 2f, cardRect.top + 6f, cardRect.right - 2f, cardRect.bottom + 7f)
        canvas.drawRoundRect(shadowRect, cornerPx + 2f, cornerPx + 2f, shadowPaint)

        // 2. Main translucent tinted body
        val (cStart, cMid, cEnd) = when (tint) {
            WidgetTint.MINIMAL -> Triple(
                Color.argb(alpha, 24, 34, 52),
                Color.argb((alpha * 0.90f).toInt(), 18, 25, 40),
                Color.argb(alpha, 28, 22, 38)
            )
            WidgetTint.BLAUGRANA -> Triple(
                Color.argb(alpha, 0, 62, 130),
                Color.argb((alpha * 0.92f).toInt(), 16, 28, 64),
                Color.argb(alpha, 138, 12, 62)
            )
            WidgetTint.MIDNIGHT -> Triple(
                Color.argb((alpha + 25).coerceAtMost(235), 9, 13, 24),
                Color.argb((alpha + 20).coerceAtMost(230), 12, 17, 30),
                Color.argb((alpha + 25).coerceAtMost(235), 15, 20, 34)
            )
            WidgetTint.LIGHT_FROST -> Triple(
                Color.argb(alpha, 248, 250, 252),
                Color.argb((alpha * 0.92f).toInt(), 235, 242, 250),
                Color.argb(alpha, 241, 245, 249)
            )
        }

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(cStart, cMid, cEnd),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, cornerPx, cornerPx, bodyPaint)

        // 3. Diagonal top-left glass specular sheen
        val sheenStart = if (tint == WidgetTint.LIGHT_FROST) Color.argb(120, 255, 255, 255) else Color.argb(56, 255, 255, 255)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w * 0.78f, h * 0.78f,
                intArrayOf(sheenStart, Color.argb(10, 255, 255, 255), Color.TRANSPARENT),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, cornerPx, cornerPx, sheenPaint)

        // 4. Crisp 3D rim border
        val rimColor = if (tint == WidgetTint.LIGHT_FROST) {
            Color.argb(165, 255, 255, 255)
        } else {
            Color.argb(105, 255, 255, 255)
        }
        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = rimColor
        }
        canvas.drawRoundRect(cardRect, cornerPx, cornerPx, rimPaint)

        return bmp
    }

    fun isLight(tint: WidgetTint): Boolean = tint == WidgetTint.LIGHT_FROST
}
