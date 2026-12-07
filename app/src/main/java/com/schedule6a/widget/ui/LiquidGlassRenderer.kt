package com.schedule6a.widget.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.schedule6a.widget.model.GraphicsQuality
import com.schedule6a.widget.model.WidgetStyleConfig
import kotlin.math.PI
import kotlin.math.sin

object LiquidGlassRenderer {

    fun renderGlassCardBitmap(
        config: WidgetStyleConfig,
        widthPx: Int = 720,
        heightPx: Int = 460,
        isBreak: Boolean,
        isFinished: Boolean
    ): Bitmap {
        val quality = config.graphicsQuality
        val w = if (quality == GraphicsQuality.LOW) 420 else widthPx.coerceIn(320, 840)
        val h = if (quality == GraphicsQuality.LOW) 270 else heightPx.coerceIn(200, 560)
        val scaleFactor = w / 720f
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val radius = (config.cornerRadiusDp * 2.15f * scaleFactor).coerceIn(18f, h * 0.42f)
        val rect = RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f)
        val clipPath = Path().apply { addRoundRect(rect, radius, radius, Path.Direction.CW) }

        val alphaFrac = (config.glassAlphaPercent.coerceIn(35, 96) / 100f)
        val baseAlphaTop = (alphaFrac * 245).toInt().coerceIn(85, 250)
        val baseAlphaBot = (alphaFrac * 255).toInt().coerceIn(95, 255)

        val pColor = config.accentTheme.primaryArgb
        val lColor = config.accentTheme.lightArgb

        canvas.save()
        canvas.clipPath(clipPath)

        if (quality == GraphicsQuality.LOW) {
            val flatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(baseAlphaTop, 21, 21, 25)
            }
            canvas.drawRoundRect(rect, radius, radius, flatPaint)
            canvas.restore()
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.6f
                color = Color.argb(46, 255, 255, 255)
            }
            canvas.drawRoundRect(rect, radius, radius, borderPaint)
            return bmp
        }

        val accentColor = when {
            isBreak -> Color.argb(65, 255, 159, 10)
            isFinished -> Color.argb(38, 142, 142, 147)
            else -> Color.argb(66, Color.red(pColor), Color.green(pColor), Color.blue(pColor))
        }
        val secondaryGlow = when {
            isBreak -> Color.argb(44, 255, 214, 10)
            isFinished -> Color.argb(26, 99, 99, 102)
            else -> Color.argb(54, Color.red(lColor), Color.green(lColor), Color.blue(lColor))
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                Color.argb(baseAlphaTop, 28, 30, 38),
                Color.argb(baseAlphaBot, 16, 17, 23),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        val bloomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.22f, h * 0.28f, w * 0.65f,
                intArrayOf(accentColor, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, bloomPaint)

        if (quality == GraphicsQuality.LIQUID_GLASS) {
            val cornerRefraction = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.86f, h * 0.16f, w * 0.50f,
                    intArrayOf(secondaryGlow, Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, cornerRefraction)

            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w * 0.72f, h * 0.55f,
                    intArrayOf(
                        Color.argb(54, 255, 255, 255),
                        Color.argb(18, 210, 235, 255),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.38f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, sheenPaint)

            val innerRect = RectF(4f, 4f, w - 4f, h - 4f)
            val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    intArrayOf(
                        Color.argb(120, 255, 255, 255),
                        Color.argb(52, Color.red(lColor), Color.green(lColor), Color.blue(lColor)),
                        Color.argb(15, 255, 255, 255),
                        Color.argb(85, 255, 255, 255)
                    ),
                    floatArrayOf(0f, 0.3f, 0.7f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(innerRect, (radius - 3f).coerceAtLeast(4f), (radius - 3f).coerceAtLeast(4f), innerPaint)
        } else {
            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h * 0.45f,
                    Color.argb(28, 255, 255, 255),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, sheenPaint)
        }

        canvas.restore()

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = if (quality == GraphicsQuality.LIQUID_GLASS) 2.8f else 2f
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(
                    Color.argb(if (quality == GraphicsQuality.LIQUID_GLASS) 185 else 95, 255, 255, 255),
                    Color.argb(42, 255, 255, 255),
                    Color.argb(
                        if (quality == GraphicsQuality.LIQUID_GLASS) 130 else 60,
                        Color.red(lColor),
                        Color.green(lColor),
                        Color.blue(lColor)
                    )
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, rimPaint)

        return bmp
    }

    fun renderLiquidProgressBitmap(
        config: WidgetStyleConfig,
        widthPx: Int = 640,
        heightPx: Int = 28,
        progressPercent: Int,
        isBreak: Boolean,
        isFinished: Boolean,
        animatedLine: Boolean = true,
        phaseTick: Int = 0
    ): Bitmap {
        val quality = config.graphicsQuality
        val w = widthPx.coerceIn(240, 800)
        val h = heightPx.coerceIn(18, 44)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val padY = h * 0.26f
        val trackTop = padY
        val trackBot = h - padY
        val trackR = (trackBot - trackTop) / 2f
        val trackRect = RectF(2f, trackTop, w - 2f, trackBot)

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (quality == GraphicsQuality.LIQUID_GLASS) Color.argb(56, 255, 255, 255) else Color.argb(42, 255, 255, 255)
        }
        canvas.drawRoundRect(trackRect, trackR, trackR, trackPaint)

        val pct = progressPercent.coerceIn(0, 100) / 100f
        val fillRight = (2f + (w - 4f) * pct).coerceAtLeast(if (pct > 0f) trackTop + (trackBot - trackTop) else 0f)
        if (pct > 0f && fillRight > 2f) {
            val fillRect = RectF(2f, trackTop, fillRight.coerceAtMost(w - 2f), trackBot)
            val pColor = config.accentTheme.primaryArgb
            val lColor = config.accentTheme.lightArgb
            val cStart: Int
            val cMid: Int
            val cEnd: Int
            when {
                isFinished -> {
                    cStart = Color.rgb(99, 99, 102)
                    cMid = Color.rgb(142, 142, 147)
                    cEnd = Color.rgb(174, 174, 178)
                }
                isBreak -> {
                    cStart = Color.rgb(255, 149, 0)
                    cMid = Color.rgb(255, 204, 0)
                    cEnd = Color.rgb(255, 230, 120)
                }
                else -> {
                    cStart = pColor
                    cMid = lColor
                    cEnd = Color.rgb(
                        ((Color.red(lColor) + 255) / 2),
                        ((Color.green(lColor) + 255) / 2),
                        ((Color.blue(lColor) + 255) / 2)
                    )
                }
            }

            if (quality != GraphicsQuality.LOW && !isFinished) {
                val glowRect = RectF(fillRect.left, 1f, fillRect.right, h - 1f)
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        glowRect.left, 0f, glowRect.right, 0f,
                        Color.argb(24, Color.red(cStart), Color.green(cStart), Color.blue(cStart)),
                        Color.argb(72, Color.red(cEnd), Color.green(cEnd), Color.blue(cEnd)),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(glowRect, h / 2f, h / 2f, glowPaint)
            }

            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    fillRect.left, 0f, fillRect.right, 0f,
                    intArrayOf(cStart, cMid, cEnd),
                    floatArrayOf(0f, 0.7f, 1f),
                    Shader.TileMode.CLAMP
                )
            }

            if (animatedLine && quality != GraphicsQuality.LOW && fillRect.width() > trackR * 3) {
                val wavePath = Path().apply {
                    addRoundRect(fillRect, trackR, trackR, Path.Direction.CW)
                }
                canvas.save()
                canvas.clipPath(wavePath)
                canvas.drawRoundRect(fillRect, trackR, trackR, fillPaint)

                val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(if (quality == GraphicsQuality.LIQUID_GLASS) 115 else 75, 255, 255, 255)
                    style = Paint.Style.FILL
                }
                val shimmerPath = Path()
                val phase = (phaseTick % 12) * (PI / 6.0)
                val steps = 16
                shimmerPath.moveTo(fillRect.left, fillRect.top)
                for (i in 0..steps) {
                    val x = fillRect.left + (fillRect.width() * i / steps.toFloat())
                    val y = fillRect.top + (fillRect.height() * 0.36f) +
                        (sin(i * 0.9 + phase).toFloat() * (fillRect.height() * 0.14f))
                    shimmerPath.lineTo(x, y)
                }
                shimmerPath.lineTo(fillRect.right, fillRect.top)
                shimmerPath.close()
                canvas.drawPath(shimmerPath, wavePaint)
                canvas.restore()
            } else {
                canvas.drawRoundRect(fillRect, trackR, trackR, fillPaint)
            }

            if (quality != GraphicsQuality.LOW && pct in 0.03f..0.98f) {
                val tipX = fillRect.right - trackR
                val tipY = h / 2f
                val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(235, 255, 255, 255)
                }
                canvas.drawCircle(tipX.coerceAtLeast(trackR + 2f), tipY, trackR * 0.72f, tipPaint)
            }
        }

        return bmp
    }
}
