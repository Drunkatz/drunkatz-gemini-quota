package com.catnip.quota.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.catnip.quota.ui.catnip.CatnipMoodStage
import com.catnip.quota.ui.catnip.moodStageFor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders high-DPI Bitmap artwork of the Catnip-Drunk Cat holding the Quota Jar for
 * Android Home Screen AppWidgets (1x1, 2x2, 3x3) across all 4 comedy mood stages!
 */
object CatnipWidgetRenderer {

    private fun potionColorInt(ratio: Float): Int = when {
        ratio >= 0.65f -> Color.parseColor("#34F5B5")
        ratio >= 0.30f -> Color.parseColor("#FFB84D")
        ratio > 0.08f -> Color.parseColor("#FF8A4C")
        else -> Color.parseColor("#FF5E7E")
    }

    fun renderCatJarBitmap(
        remainingRatio: Float,
        sizePx: Int = 320,
        drawPercentInsideJar: Boolean = false
    ): Bitmap {
        val clamped = remainingRatio.coerceIn(0f, 1f)
        val stage = moodStageFor(clamped)
        val potionCol = potionColorInt(clamped)

        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val w = sizePx.toFloat()
        val h = sizePx.toFloat()
        val cx = w * 0.5f
        val cy = h * 0.5f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Ambient aura
        paint.shader = RadialGradient(
            cx, cy, w * 0.49f,
            Color.argb(if (stage == CatnipMoodStage.OVERFLOWING) 96 else 64, Color.red(potionCol), Color.green(potionCol), Color.blue(potionCol)),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, w * 0.49f, paint)
        paint.shader = null

        // Outer quota progress ring
        val pad = w * 0.055f
        val ringRect = RectF(pad, pad, w - pad, h - pad)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = w * 0.036f
        paint.color = Color.argb(38, 255, 255, 255)
        canvas.drawArc(ringRect, -90f, 360f, false, paint)

        paint.strokeWidth = w * 0.044f
        paint.color = potionCol
        canvas.drawArc(ringRect, -90f, (360f * clamped).coerceAtLeast(10f), false, paint)

        // 2. Stage-specific background details
        paint.style = Paint.Style.FILL
        when (stage) {
            CatnipMoodStage.OVERFLOWING -> {
                drawLeaf(canvas, w * 0.19f, h * 0.24f, w * 0.068f, Color.parseColor("#34F5B5"))
                drawLeaf(canvas, w * 0.81f, h * 0.23f, w * 0.065f, Color.parseColor("#7CFAC9"))
                paint.color = Color.parseColor("#FFF066")
                canvas.drawCircle(w * 0.16f, h * 0.36f, w * 0.022f, paint)
                canvas.drawCircle(w * 0.84f, h * 0.34f, w * 0.02f, paint)
            }
            CatnipMoodStage.CHILL -> {
                drawLeaf(canvas, w * 0.20f, h * 0.24f, w * 0.055f, Color.parseColor("#34F5B5"))
                drawLeaf(canvas, w * 0.80f, h * 0.26f, w * 0.05f, Color.parseColor("#7CFAC9"))
            }
            CatnipMoodStage.WITHDRAWAL -> {
                paint.color = Color.parseColor("#22D3EE")
                canvas.drawCircle(w * 0.17f, h * 0.32f, w * 0.03f, paint)
                canvas.drawCircle(w * 0.83f, h * 0.35f, w * 0.026f, paint)
            }
            CatnipMoodStage.KO_EMPTY -> {
                // Cute floating ghost soul leaving cat's head!
                val sx = w * 0.77f
                val sy = h * 0.22f
                paint.color = Color.argb(230, 255, 255, 255)
                canvas.drawCircle(sx, sy, w * 0.062f, paint)
                canvas.drawOval(RectF(sx - w * 0.048f, sy, sx + w * 0.048f, sy + h * 0.075f), paint)
                paint.color = Color.parseColor("#0F172A")
                canvas.drawCircle(sx - w * 0.02f, sy - w * 0.004f, w * 0.012f, paint)
                canvas.drawCircle(sx + w * 0.02f, sy - w * 0.004f, w * 0.012f, paint)
            }
        }

        // 3. Cat character (slight funny tilt when KO or Overflowing!)
        canvas.save()
        val tilt = when (stage) {
            CatnipMoodStage.OVERFLOWING -> -5f
            CatnipMoodStage.KO_EMPTY -> 11f
            CatnipMoodStage.WITHDRAWAL -> -3f
            CatnipMoodStage.CHILL -> 0f
        }
        canvas.rotate(tilt, cx, cy)

        val fur = if (stage == CatnipMoodStage.KO_EMPTY) Color.parseColor("#E5DFD7") else Color.parseColor("#F6EFE6")
        val furShade = Color.parseColor("#DDCFC0")
        val earIn = if (stage == CatnipMoodStage.KO_EMPTY) Color.parseColor("#D49BA8") else Color.parseColor("#FF93A9")
        val earTipY = if (stage == CatnipMoodStage.KO_EMPTY) h * 0.22f else h * 0.14f

        // Ears
        paint.style = Paint.Style.FILL
        paint.color = fur
        canvas.drawPath(Path().apply {
            moveTo(w * 0.27f, h * 0.39f)
            lineTo(if (stage == CatnipMoodStage.KO_EMPTY) w * 0.21f else w * 0.29f, earTipY)
            lineTo(w * 0.45f, h * 0.26f)
            close()
        }, paint)
        canvas.drawPath(Path().apply {
            moveTo(w * 0.73f, h * 0.39f)
            lineTo(if (stage == CatnipMoodStage.KO_EMPTY) w * 0.79f else w * 0.71f, earTipY)
            lineTo(w * 0.55f, h * 0.26f)
            close()
        }, paint)

        paint.color = earIn
        canvas.drawPath(Path().apply {
            moveTo(w * 0.30f, h * 0.35f)
            lineTo(if (stage == CatnipMoodStage.KO_EMPTY) w * 0.25f else w * 0.32f, earTipY + h * 0.05f)
            lineTo(w * 0.42f, h * 0.27f)
            close()
        }, paint)
        canvas.drawPath(Path().apply {
            moveTo(w * 0.70f, h * 0.35f)
            lineTo(if (stage == CatnipMoodStage.KO_EMPTY) w * 0.75f else w * 0.68f, earTipY + h * 0.05f)
            lineTo(w * 0.58f, h * 0.27f)
            close()
        }, paint)

        if (stage != CatnipMoodStage.KO_EMPTY) {
            drawLeaf(canvas, w * 0.66f, h * 0.18f, w * 0.075f, Color.parseColor("#34F5B5"))
        }

        // Chubby head
        paint.color = fur
        canvas.drawOval(RectF(w * 0.23f, h * 0.22f, w * 0.77f, h * 0.58f), paint)

        // Forehead stripes
        paint.style = Paint.Style.STROKE
        paint.color = Color.parseColor("#D5C1AE")
        paint.strokeWidth = w * 0.022f
        canvas.drawLine(cx, h * 0.23f, cx, h * 0.295f, paint)
        paint.strokeWidth = w * 0.018f
        canvas.drawLine(cx - w * 0.05f, h * 0.24f, cx - w * 0.04f, h * 0.29f, paint)
        canvas.drawLine(cx + w * 0.05f, h * 0.24f, cx + w * 0.04f, h * 0.29f, paint)

        // Cheeks
        paint.style = Paint.Style.FILL
        paint.color = when (stage) {
            CatnipMoodStage.OVERFLOWING -> Color.argb(200, 255, 77, 141)
            CatnipMoodStage.KO_EMPTY -> Color.argb(95, 148, 163, 184)
            else -> Color.argb(150, 255, 107, 157)
        }
        canvas.drawOval(RectF(w * 0.26f, h * 0.41f, w * 0.37f, h * 0.47f), paint)
        canvas.drawOval(RectF(w * 0.63f, h * 0.41f, w * 0.74f, h * 0.47f), paint)

        // Eyes
        val eyeR = w * 0.065f
        if (stage == CatnipMoodStage.KO_EMPTY) {
            drawXEye(canvas, w * 0.39f, h * 0.375f, eyeR * 0.85f, Color.parseColor("#FF5E7E"))
            drawXEye(canvas, w * 0.61f, h * 0.375f, eyeR * 0.85f, Color.parseColor("#FF5E7E"))
        } else {
            val spCol = when (stage) {
                CatnipMoodStage.OVERFLOWING -> Color.parseColor("#00B894")
                CatnipMoodStage.WITHDRAWAL -> Color.parseColor("#FF5E7E")
                else -> Color.parseColor("#102A43")
            }
            drawSpiralEye(canvas, w * 0.39f, h * 0.375f, eyeR, 0.4f, spCol)
            drawSpiralEye(canvas, w * 0.61f, h * 0.375f, eyeR, -0.4f, spCol)
        }

        // Nose & mouth
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#FF7A9A")
        canvas.drawCircle(cx, h * 0.425f, w * 0.02f, paint)

        paint.style = Paint.Style.STROKE
        paint.color = Color.parseColor("#334155")
        paint.strokeWidth = w * 0.019f
        when (stage) {
            CatnipMoodStage.KO_EMPTY -> {
                canvas.drawPath(Path().apply {
                    moveTo(cx - w * 0.065f, h * 0.475f)
                    quadTo(cx - w * 0.03f, h * 0.445f, cx, h * 0.472f)
                    quadTo(cx + w * 0.03f, h * 0.445f, cx + w * 0.065f, h * 0.475f)
                }, paint)
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#FF7A9A")
                canvas.drawOval(RectF(cx + w * 0.015f, h * 0.465f, cx + w * 0.062f, h * 0.498f), paint)
            }
            CatnipMoodStage.WITHDRAWAL -> {
                canvas.drawOval(RectF(cx - w * 0.032f, h * 0.445f, cx + w * 0.032f, h * 0.49f), paint)
            }
            else -> {
                canvas.drawPath(Path().apply {
                    moveTo(cx - w * 0.055f, h * 0.45f)
                    quadTo(cx - w * 0.025f, h * 0.485f, cx, h * 0.452f)
                    quadTo(cx + w * 0.025f, h * 0.485f, cx + w * 0.055f, h * 0.45f)
                }, paint)
                paint.style = Paint.Style.FILL
                paint.color = Color.parseColor("#FF7A9A")
                canvas.drawOval(RectF(cx - w * 0.022f, h * 0.462f, cx + w * 0.022f, h * 0.50f), paint)
            }
        }

        // 4. Glass Quota Jar (extra spacious when drawing % inside jar for 1x1!)
        val jarLeft = if (drawPercentInsideJar) w * 0.24f else w * 0.29f
        val jarTop = if (drawPercentInsideJar) h * 0.50f else h * 0.52f
        val jarW = if (drawPercentInsideJar) w * 0.52f else w * 0.42f
        val jarH = if (drawPercentInsideJar) h * 0.39f else h * 0.35f
        val jarRect = RectF(jarLeft, jarTop, jarLeft + jarW, jarTop + jarH)
        val jarCorner = w * 0.08f

        // Lid rim
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#CBD5E1")
        canvas.drawRoundRect(
            RectF(jarLeft + jarW * 0.14f, jarTop - h * 0.035f, jarLeft + jarW * 0.86f, jarTop + h * 0.01f),
            w * 0.02f, w * 0.02f, paint
        )

        // Dark glass interior
        paint.color = Color.argb(232, 13, 27, 42)
        canvas.drawRoundRect(jarRect, jarCorner, jarCorner, paint)

        // Clipped liquid inside jar
        canvas.save()
        val clipPath = Path().apply { addRoundRect(jarRect, jarCorner, jarCorner, Path.Direction.CW) }
        canvas.clipPath(clipPath)
        if (clamped > 0.02f) {
            val liqH = jarH * (0.08f + 0.92f * clamped)
            val liqTop = (jarTop + jarH) - liqH
            paint.shader = LinearGradient(
                0f, liqTop, 0f, jarTop + jarH,
                potionCol,
                Color.argb(170, Color.red(potionCol), Color.green(potionCol), Color.blue(potionCol)),
                Shader.TileMode.CLAMP
            )
            val liqPath = Path().apply {
                moveTo(jarLeft, jarTop + jarH)
                lineTo(jarLeft, liqTop)
                for (i in 0..12) {
                    val u = i / 12f
                    lineTo(jarLeft + jarW * u, liqTop + sin(u * 2.0 * PI).toFloat() * h * 0.018f)
                }
                lineTo(jarLeft + jarW, jarTop + jarH)
                close()
            }
            canvas.drawPath(liqPath, paint)
            paint.shader = null
        }
        canvas.restore()

        // Overflowing foam when >= 85%
        if (stage == CatnipMoodStage.OVERFLOWING) {
            val fy = jarTop - h * 0.012f
            paint.color = Color.parseColor("#34F5B5")
            canvas.drawCircle(jarLeft + jarW * 0.25f, fy, w * 0.052f, paint)
            canvas.drawCircle(jarLeft + jarW * 0.75f, fy, w * 0.05f, paint)
            paint.color = Color.parseColor("#7CFAC9")
            canvas.drawCircle(jarLeft + jarW * 0.50f, fy - h * 0.016f, w * 0.06f, paint)
            drawLeaf(canvas, jarLeft + jarW * 0.50f, fy - h * 0.05f, w * 0.06f, Color.parseColor("#00E676"))
        }

        // Jar outline
        paint.style = Paint.Style.STROKE
        paint.color = potionCol
        paint.strokeWidth = w * 0.025f
        canvas.drawRoundRect(jarRect, jarCorner, jarCorner, paint)

        // Draw crisp % right INSIDE the jar for 1x1 Widget!
        if (drawPercentInsideJar) {
            val pctStr = "${(clamped * 100f).roundToInt()}%"
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textAlign = Paint.Align.CENTER
                textSize = jarH * 0.50f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val textY = jarTop + jarH * 0.54f - (textPaint.descent() + textPaint.ascent()) / 2f
            // Dark outline stroke for maximum legibility over bright green OR dark empty jar
            textPaint.style = Paint.Style.STROKE
            textPaint.strokeWidth = w * 0.042f
            textPaint.color = Color.parseColor("#090E1A")
            canvas.drawText(pctStr, jarRect.centerX(), textY, textPaint)

            textPaint.style = Paint.Style.FILL
            textPaint.color = Color.WHITE
            canvas.drawText(pctStr, jarRect.centerX(), textY, textPaint)
        }

        // Cute Cat Paws gripping both sides of jar
        paint.style = Paint.Style.FILL
        paint.color = furShade
        canvas.drawOval(RectF(jarLeft - w * 0.065f, jarTop + jarH * 0.28f, jarLeft + w * 0.06f, jarTop + jarH * 0.54f), paint)
        canvas.drawOval(RectF(jarLeft + jarW - w * 0.06f, jarTop + jarH * 0.28f, jarLeft + jarW + w * 0.065f, jarTop + jarH * 0.54f), paint)
        paint.color = fur
        canvas.drawOval(RectF(jarLeft - w * 0.055f, jarTop + jarH * 0.26f, jarLeft + w * 0.055f, jarTop + jarH * 0.50f), paint)
        canvas.drawOval(RectF(jarLeft + jarW - w * 0.055f, jarTop + jarH * 0.26f, jarLeft + jarW + w * 0.055f, jarTop + jarH * 0.50f), paint)

        canvas.restore()
        return bmp
    }

    private fun drawSpiralEye(canvas: Canvas, cx: Float, cy: Float, r: Float, startAngle: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.FILL
        p.color = Color.WHITE
        canvas.drawCircle(cx, cy, r * 1.06f, p)

        p.style = Paint.Style.STROKE
        p.color = color
        p.strokeWidth = (r * 0.22f).coerceAtLeast(2.2f)
        p.strokeCap = Paint.Cap.ROUND
        val path = Path()
        val pts = 32
        for (i in 0..pts) {
            val t = i / pts.toFloat()
            val rad = r * 0.88f * t
            val th = startAngle + t * 2.1f * 2f * PI.toFloat()
            val x = cx + cos(th) * rad
            val y = cy + sin(th) * rad
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, p)
    }

    private fun drawXEye(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.FILL
        p.color = Color.WHITE
        canvas.drawCircle(cx, cy, r * 1.15f, p)

        p.style = Paint.Style.STROKE
        p.color = color
        p.strokeWidth = (r * 0.34f).coerceAtLeast(3f)
        p.strokeCap = Paint.Cap.ROUND
        val d = r * 0.62f
        canvas.drawLine(cx - d, cy - d, cx + d, cy + d, p)
        canvas.drawLine(cx + d, cy - d, cx - d, cy + d, p)
    }

    private fun drawLeaf(canvas: Canvas, cx: Float, cy: Float, s: Float, color: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
        canvas.drawPath(Path().apply {
            moveTo(cx, cy - s * 0.72f)
            quadTo(cx + s * 0.78f, cy - s * 0.1f, cx, cy + s * 0.68f)
            quadTo(cx - s * 0.78f, cy - s * 0.1f, cx, cy - s * 0.72f)
            close()
        }, p)
    }
}
