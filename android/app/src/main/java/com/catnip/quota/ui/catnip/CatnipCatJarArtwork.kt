package com.catnip.quota.ui.catnip

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.catnip.quota.ui.theme.CatnipColors
import com.catnip.quota.ui.theme.ratioColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class CatnipMoodStage {
    OVERFLOWING, // >= 85%: เมาแคทนิปล้นขวด!
    CHILL,       // 35..84%: เคลิ้มกำลังดี
    WITHDRAWAL,  // 10..34%: ของเริ่มขาด มือสั่นเหงื่อแตก
    KO_EMPTY     // < 10%: แมวไม่ไหวแล้ว catnip หมด เอื้อๆๆๆ
}

fun moodStageFor(remainingRatio: Float): CatnipMoodStage = when {
    remainingRatio >= 0.85f -> CatnipMoodStage.OVERFLOWING
    remainingRatio >= 0.35f -> CatnipMoodStage.CHILL
    remainingRatio >= 0.10f -> CatnipMoodStage.WITHDRAWAL
    else -> CatnipMoodStage.KO_EMPTY
}

/**
 * Hilarious expressive animated Catnip-Drunk Cat holding a glowing glass Quota Jar!
 * - >= 85% (OVERFLOWING): Catnip foam & leaves literally overflow out of the jar, giant dizzy spirals, tongue flopped!
 * - 35-84% (CHILL): Happy mellow wobble, sloshing potion, drifting catnip leaves.
 * - 10-34% (WITHDRAWAL): Rapid shivering tremor, flying sweat drops, frantic eyes clutching nearly-empty jar!
 * - < 10% (KO_EMPTY): Dramatic side slump, X_X knocked-out eyes, floating cat soul leaving head, empty jar!
 */
@Composable
fun CatnipCatJarArtwork(
    remainingRatio: Float,
    modifier: Modifier = Modifier,
    size: Dp = 120.dp,
    showPercentPill: Boolean = true,
    showComedyCaption: Boolean = false,
    isListeningMic: Boolean = false
) {
    val clamped = remainingRatio.coerceIn(0f, 1f)
    val stage = moodStageFor(clamped)
    val potionColor = ratioColor(clamped)
    val infinite = rememberInfiniteTransition(label = "catnip_cat_comedy")

    val wobbleDeg by infinite.animateFloat(
        initialValue = when (stage) {
            CatnipMoodStage.OVERFLOWING -> -9f
            CatnipMoodStage.CHILL -> -5f
            CatnipMoodStage.WITHDRAWAL -> -4f
            CatnipMoodStage.KO_EMPTY -> 10f
        },
        targetValue = when (stage) {
            CatnipMoodStage.OVERFLOWING -> 9f
            CatnipMoodStage.CHILL -> 5f
            CatnipMoodStage.WITHDRAWAL -> 4f
            CatnipMoodStage.KO_EMPTY -> 16f
        },
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (stage) {
                    CatnipMoodStage.WITHDRAWAL -> 110 // rapid shiver!
                    CatnipMoodStage.OVERFLOWING -> 1100
                    CatnipMoodStage.KO_EMPTY -> 2400
                    CatnipMoodStage.CHILL -> 1800
                },
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wobble"
    )

    val floatOffset by infinite.animateFloat(
        initialValue = if (stage == CatnipMoodStage.KO_EMPTY) 2f else -3.5f,
        targetValue = if (stage == CatnipMoodStage.KO_EMPTY) 5f else 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (stage == CatnipMoodStage.WITHDRAWAL) 160 else 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float"
    )

    val spiralAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (stage) {
                    CatnipMoodStage.OVERFLOWING -> 1400
                    CatnipMoodStage.WITHDRAWAL -> 850
                    else -> 2600
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "spiral"
    )

    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave"
    )

    val particlePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showComedyCaption) {
            val bubbleText = when {
                isListeningMic -> "🎤 ว่ามาเลยเจ้านาย เหมียวฟังอยู่!"
                stage == CatnipMoodStage.OVERFLOWING -> "เมาล้นขวดแล้วเหมียว!! 🌿🤪✨"
                stage == CatnipMoodStage.CHILL -> "เคลิ้มกำลังดี~ ปั่นงานต่อ! 😸"
                stage == CatnipMoodStage.WITHDRAWAL -> "ของเริ่มขาด!! มือสั่นแล้ว! 😿💦"
                else -> "ไม่ไหวแล้ว catnip หมด... เอื้อๆๆๆ 😵💀"
            }
            Box(
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .background(CatnipColors.BgDeep.copy(alpha = 0.92f), RoundedCornerShape(12.dp))
                    .border(1.dp, potionColor.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = bubbleText,
                    color = if (stage == CatnipMoodStage.KO_EMPTY) CatnipColors.DangerCoral else CatnipColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }

        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(size)) {
                val w = this.size.width
                val h = this.size.height
                val cx = w * 0.5f
                val cy = h * 0.5f + floatOffset

                // 1. Ambient glow + quota ring
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (isListeningMic) CatnipColors.CatnipViolet else potionColor).copy(alpha = if (stage == CatnipMoodStage.OVERFLOWING) 0.36f else 0.24f),
                            Color.Transparent
                        ),
                        center = Offset(cx, cy),
                        radius = w * 0.49f
                    ),
                    radius = w * 0.49f,
                    center = Offset(cx, cy)
                )

                val ringPad = w * 0.05f
                drawArc(
                    color = Color.White.copy(alpha = 0.12f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(ringPad, ringPad),
                    size = Size(w - ringPad * 2f, h - ringPad * 2f),
                    style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
                )
                drawArc(
                    color = if (isListeningMic) CatnipColors.CatnipViolet else potionColor,
                    startAngle = -90f,
                    sweepAngle = (360f * clamped).coerceAtLeast(8f),
                    useCenter = false,
                    topLeft = Offset(ringPad, ringPad),
                    size = Size(w - ringPad * 2f, h - ringPad * 2f),
                    style = Stroke(width = w * 0.04f, cap = StrokeCap.Round)
                )

                // 2. Stage-specific floating background particles!
                when (stage) {
                    CatnipMoodStage.OVERFLOWING -> {
                        // Catnip leaf explosion + sparkles orbiting!
                        for (i in 0..3) {
                            val p = (particlePhase + i * 0.25f) % 1f
                            val lx = w * (0.16f + i * 0.22f) + sin(p * 2 * PI).toFloat() * w * 0.04f
                            val ly = h * 0.34f - p * h * 0.24f
                            drawCatnipLeaf(
                                Offset(lx, ly),
                                w * 0.068f,
                                CatnipColors.CatnipMint.copy(alpha = (1f - p).coerceIn(0.2f, 0.95f))
                            )
                        }
                        // Sparkle stars
                        drawCircle(Color(0xFFFFF066), radius = w * 0.022f, center = Offset(w * 0.17f, h * 0.28f + floatOffset))
                        drawCircle(Color(0xFF7CFAC9), radius = w * 0.020f, center = Offset(w * 0.84f, h * 0.24f - floatOffset))
                    }
                    CatnipMoodStage.CHILL -> {
                        val l1Y = h * 0.26f - particlePhase * h * 0.14f
                        drawCatnipLeaf(Offset(w * 0.20f, l1Y), w * 0.055f, CatnipColors.CatnipMint.copy(alpha = 1f - particlePhase))
                        val p2 = (particlePhase + 0.5f) % 1f
                        drawCatnipLeaf(Offset(w * 0.80f, h * 0.28f - p2 * h * 0.14f), w * 0.05f, Color(0xFF7CFAC9).copy(alpha = 1f - p2))
                    }
                    CatnipMoodStage.WITHDRAWAL -> {
                        // Flying panic sweat drops & shiver lines!
                        val dropY = h * 0.26f + particlePhase * h * 0.12f
                        drawSweatDrop(Offset(w * 0.17f, dropY), w * 0.04f, CatnipColors.CatnipCyan.copy(alpha = 1f - particlePhase))
                        drawSweatDrop(Offset(w * 0.83f, h * 0.30f + ((particlePhase + 0.5f) % 1f) * h * 0.12f), w * 0.036f, CatnipColors.CatnipCyan)
                    }
                    CatnipMoodStage.KO_EMPTY -> {
                        // Dramatic floating ghost-soul drifting out of cat's head!!
                        val soulY = h * 0.28f - particlePhase * h * 0.20f
                        val soulX = w * 0.76f + sin(particlePhase * 2 * PI).toFloat() * w * 0.035f
                        val soulAlpha = (1f - particlePhase * 0.7f).coerceIn(0.25f, 0.9f)
                        drawCircle(Color.White.copy(alpha = soulAlpha * 0.85f), radius = w * 0.065f, center = Offset(soulX, soulY))
                        drawOval(
                            color = Color.White.copy(alpha = soulAlpha * 0.75f),
                            topLeft = Offset(soulX - w * 0.05f, soulY),
                            size = Size(w * 0.10f, h * 0.08f)
                        )
                        // Ghost cute eyes
                        drawCircle(Color(0xFF0F172A).copy(alpha = soulAlpha), radius = w * 0.011f, center = Offset(soulX - w * 0.02f, soulY - w * 0.005f))
                        drawCircle(Color(0xFF0F172A).copy(alpha = soulAlpha), radius = w * 0.011f, center = Offset(soulX + w * 0.02f, soulY - w * 0.005f))
                    }
                }

                // 3. Cat character + Quota Jar
                rotate(degrees = wobbleDeg, pivot = Offset(cx, cy)) {
                    val furColor = if (stage == CatnipMoodStage.KO_EMPTY) Color(0xFFE5DFD7) else Color(0xFFF6EFE6)
                    val furShade = Color(0xFFDDCFC0)
                    val earInner = if (stage == CatnipMoodStage.KO_EMPTY) Color(0xFFD49BA8) else Color(0xFFFF93A9)

                    // Ears (droopy when KO_EMPTY!)
                    val earTipY = if (stage == CatnipMoodStage.KO_EMPTY) h * 0.23f else h * 0.16f
                    val leftEar = Path().apply {
                        moveTo(w * 0.28f, h * 0.40f)
                        lineTo(if (stage == CatnipMoodStage.KO_EMPTY) w * 0.22f else w * 0.30f, earTipY)
                        lineTo(w * 0.45f, h * 0.28f)
                        close()
                    }
                    val rightEar = Path().apply {
                        moveTo(w * 0.72f, h * 0.40f)
                        lineTo(if (stage == CatnipMoodStage.KO_EMPTY) w * 0.78f else w * 0.70f, earTipY)
                        lineTo(w * 0.55f, h * 0.28f)
                        close()
                    }
                    drawPath(leftEar, color = furColor)
                    drawPath(rightEar, color = furColor)

                    val leftEarIn = Path().apply {
                        moveTo(w * 0.31f, h * 0.36f)
                        lineTo(if (stage == CatnipMoodStage.KO_EMPTY) w * 0.26f else w * 0.325f, earTipY + h * 0.05f)
                        lineTo(w * 0.42f, h * 0.29f)
                        close()
                    }
                    val rightEarIn = Path().apply {
                        moveTo(w * 0.69f, h * 0.36f)
                        lineTo(if (stage == CatnipMoodStage.KO_EMPTY) w * 0.74f else w * 0.675f, earTipY + h * 0.05f)
                        lineTo(w * 0.58f, h * 0.29f)
                        close()
                    }
                    drawPath(leftEarIn, color = earInner)
                    drawPath(rightEarIn, color = earInner)

                    if (stage != CatnipMoodStage.KO_EMPTY) {
                        drawCatnipLeaf(Offset(w * 0.66f, h * 0.20f), w * 0.075f, CatnipColors.CatnipMint)
                    }

                    // Chubby Head
                    drawOval(
                        color = furColor,
                        topLeft = Offset(w * 0.24f, h * 0.24f),
                        size = Size(w * 0.52f, h * 0.36f)
                    )

                    // Forehead stripes
                    val stripeColor = Color(0xFFD5C1AE)
                    drawLine(stripeColor, Offset(cx, h * 0.25f), Offset(cx, h * 0.31f), strokeWidth = w * 0.022f, cap = StrokeCap.Round)
                    drawLine(stripeColor, Offset(cx - w * 0.05f, h * 0.26f), Offset(cx - w * 0.04f, h * 0.305f), strokeWidth = w * 0.018f, cap = StrokeCap.Round)
                    drawLine(stripeColor, Offset(cx + w * 0.05f, h * 0.26f), Offset(cx + w * 0.04f, h * 0.305f), strokeWidth = w * 0.018f, cap = StrokeCap.Round)

                    // Cheeks (extra bright pink when overflowing drunk, pale blue-grey when KO!)
                    val cheekColor = when (stage) {
                        CatnipMoodStage.OVERFLOWING -> Color(0xCCFF4D8D)
                        CatnipMoodStage.KO_EMPTY -> Color(0x6694A3B8)
                        else -> Color(0x99FF6B9D)
                    }
                    drawOval(cheekColor, topLeft = Offset(w * 0.27f, h * 0.43f), size = Size(w * 0.11f, h * 0.06f))
                    drawOval(cheekColor, topLeft = Offset(w * 0.62f, h * 0.43f), size = Size(w * 0.11f, h * 0.06f))

                    // Eyes per comedy mood stage!
                    val eyeR = w * 0.064f
                    if (stage == CatnipMoodStage.KO_EMPTY) {
                        // Dramatic X_X knocked-out eyes!
                        drawXEye(Offset(w * 0.39f, h * 0.395f), eyeR * 0.8f, CatnipColors.DangerCoral)
                        drawXEye(Offset(w * 0.61f, h * 0.395f), eyeR * 0.8f, CatnipColors.DangerCoral)
                    } else {
                        val spiralCol = when (stage) {
                            CatnipMoodStage.OVERFLOWING -> Color(0xFF00B894)
                            CatnipMoodStage.WITHDRAWAL -> CatnipColors.DangerCoral
                            else -> Color(0xFF102A43)
                        }
                        drawDizzySpiralEye(Offset(w * 0.39f, h * 0.395f), eyeR, spiralAngle, spiralCol)
                        drawDizzySpiralEye(Offset(w * 0.61f, h * 0.395f), eyeR, -spiralAngle, spiralCol)
                    }

                    // Nose + hilarious Mouth expressions
                    drawCircle(Color(0xFFFF7A9A), radius = w * 0.02f, center = Offset(cx, h * 0.445f))
                    when (stage) {
                        CatnipMoodStage.KO_EMPTY -> {
                            // Tragic wavy "เอื้อๆๆๆ" mouth + faint tongue flopped sideways!
                            val tragic = Path().apply {
                                moveTo(cx - w * 0.065f, h * 0.495f)
                                quadraticTo(cx - w * 0.03f, h * 0.465f, cx, h * 0.492f)
                                quadraticTo(cx + w * 0.03f, h * 0.465f, cx + w * 0.065f, h * 0.495f)
                            }
                            drawPath(tragic, Color(0xFF334155), style = Stroke(width = w * 0.02f, cap = StrokeCap.Round))
                            // Sideways KO tongue
                            drawOval(Color(0xFFFF7A9A), topLeft = Offset(cx + w * 0.015f, h * 0.485f), size = Size(w * 0.048f, h * 0.032f))
                        }
                        CatnipMoodStage.WITHDRAWAL -> {
                            // Panicked wavy O-mouth
                            drawOval(
                                color = Color(0xFF334155),
                                topLeft = Offset(cx - w * 0.032f, h * 0.465f),
                                size = Size(w * 0.064f, h * 0.045f),
                                style = Stroke(width = w * 0.018f)
                            )
                        }
                        else -> {
                            // Goofy happy drunk ":3" + sticking-out tongue + catnip sparkle drool!
                            val mouthPath = Path().apply {
                                moveTo(cx - w * 0.055f, h * 0.47f)
                                quadraticTo(cx - w * 0.025f, h * 0.505f, cx, h * 0.472f)
                                quadraticTo(cx + w * 0.025f, h * 0.505f, cx + w * 0.055f, h * 0.47f)
                            }
                            drawPath(mouthPath, color = Color(0xFF334155), style = Stroke(width = w * 0.018f, cap = StrokeCap.Round))
                            drawOval(
                                color = Color(0xFFFF7A9A),
                                topLeft = Offset(cx - w * 0.022f, h * 0.482f),
                                size = Size(w * 0.044f, h * 0.038f)
                            )
                            if (stage == CatnipMoodStage.OVERFLOWING) {
                                // Tiny rainbow drool sparkle!
                                drawCircle(CatnipColors.CatnipCyan, radius = w * 0.016f, center = Offset(cx + w * 0.042f, h * 0.505f))
                            }
                        }
                    }

                    // Whiskers
                    val whiskerColor = Color(0xFF94A3B8)
                    drawLine(whiskerColor, Offset(w * 0.18f, h * 0.43f), Offset(w * 0.27f, h * 0.44f), strokeWidth = w * 0.012f, cap = StrokeCap.Round)
                    drawLine(whiskerColor, Offset(w * 0.17f, h * 0.47f), Offset(w * 0.27f, h * 0.465f), strokeWidth = w * 0.012f, cap = StrokeCap.Round)
                    drawLine(whiskerColor, Offset(w * 0.82f, h * 0.43f), Offset(w * 0.73f, h * 0.44f), strokeWidth = w * 0.012f, cap = StrokeCap.Round)
                    drawLine(whiskerColor, Offset(w * 0.83f, h * 0.47f), Offset(w * 0.73f, h * 0.465f), strokeWidth = w * 0.012f, cap = StrokeCap.Round)

                    // 4. Glass Quota Jar
                    val jarLeft = w * 0.31f
                    val jarTop = h * 0.53f
                    val jarW = w * 0.38f
                    val jarH = h * 0.33f
                    val jarCorner = w * 0.07f

                    // Jar neck rim
                    drawRoundRect(
                        color = Color(0xFFCBD5E1),
                        topLeft = Offset(jarLeft + jarW * 0.12f, jarTop - h * 0.035f),
                        size = Size(jarW * 0.76f, h * 0.045f),
                        cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
                    )

                    val jarPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = jarLeft,
                                top = jarTop,
                                right = jarLeft + jarW,
                                bottom = jarTop + jarH,
                                cornerRadius = CornerRadius(jarCorner, jarCorner)
                            )
                        )
                    }
                    drawPath(jarPath, color = Color(0xDD0D1B2A))

                    // Liquid inside jar
                    clipPath(jarPath) {
                        if (clamped > 0.02f) {
                            val liquidHeight = jarH * (0.06f + 0.94f * clamped)
                            val liquidTopY = (jarTop + jarH) - liquidHeight
                            val waveAmp = h * 0.02f
                            val liquidPath = Path().apply {
                                moveTo(jarLeft, jarTop + jarH)
                                lineTo(jarLeft, liquidTopY)
                                val steps = 12
                                for (i in 0..steps) {
                                    val t = i.toFloat() / steps
                                    val px = jarLeft + jarW * t
                                    val py = liquidTopY + sin(wavePhase + t * 2f * PI.toFloat()).toFloat() * waveAmp
                                    lineTo(px, py)
                                }
                                lineTo(jarLeft + jarW, jarTop + jarH)
                                close()
                            }
                            drawPath(
                                path = liquidPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(potionColor.copy(alpha = 0.95f), potionColor.copy(alpha = 0.58f)),
                                    startY = liquidTopY,
                                    endY = jarTop + jarH
                                )
                            )
                            val b1Y = (jarTop + jarH) - ((particlePhase * liquidHeight).coerceAtLeast(4f))
                            val b2Y = (jarTop + jarH) - ((((particlePhase + 0.45f) % 1f) * liquidHeight).coerceAtLeast(4f))
                            drawCircle(Color.White.copy(alpha = 0.6f), radius = w * 0.017f, center = Offset(jarLeft + jarW * 0.34f, b1Y))
                            drawCircle(Color.White.copy(alpha = 0.45f), radius = w * 0.013f, center = Offset(jarLeft + jarW * 0.66f, b2Y))
                        } else {
                            // Bone-dry jar dust specks!
                            drawCircle(Color(0x6694A3B8), radius = w * 0.014f, center = Offset(jarLeft + jarW * 0.45f, jarTop + jarH * 0.88f))
                            drawCircle(Color(0x5594A3B8), radius = w * 0.011f, center = Offset(jarLeft + jarW * 0.60f, jarTop + jarH * 0.91f))
                        }
                    }

                    // OVERFLOWING CATNIP FOAM & DRIPS spilling out the top of the jar when >= 85%!!
                    if (stage == CatnipMoodStage.OVERFLOWING) {
                        val foamY = jarTop - h * 0.015f
                        drawCircle(CatnipColors.CatnipMint, radius = w * 0.055f, center = Offset(jarLeft + jarW * 0.25f, foamY))
                        drawCircle(Color(0xFF7CFAC9), radius = w * 0.062f, center = Offset(jarLeft + jarW * 0.50f, foamY - h * 0.018f))
                        drawCircle(CatnipColors.CatnipMint, radius = w * 0.052f, center = Offset(jarLeft + jarW * 0.75f, foamY))
                        // Glowing drip down the glass side!
                        drawRoundRect(
                            color = CatnipColors.CatnipMint,
                            topLeft = Offset(jarLeft + jarW * 0.72f, jarTop),
                            size = Size(w * 0.042f, h * 0.11f + sin(wavePhase).toFloat() * h * 0.015f),
                            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
                        )
                        drawCatnipLeaf(Offset(jarLeft + jarW * 0.50f, foamY - h * 0.05f), w * 0.06f, Color(0xFF00E676))
                    }

                    // Glass outline & shine
                    drawPath(jarPath, color = potionColor.copy(alpha = 0.88f), style = Stroke(width = w * 0.022f))
                    drawLine(
                        color = Color.White.copy(alpha = 0.45f),
                        start = Offset(jarLeft + jarW * 0.16f, jarTop + jarH * 0.14f),
                        end = Offset(jarLeft + jarW * 0.16f, jarTop + jarH * 0.62f),
                        strokeWidth = w * 0.018f,
                        cap = StrokeCap.Round
                    )

                    // 5. Cute Cat Paws gripping the jar
                    drawOval(furShade, topLeft = Offset(jarLeft - w * 0.065f, jarTop + jarH * 0.30f), size = Size(w * 0.125f, h * 0.105f))
                    drawOval(furColor, topLeft = Offset(jarLeft - w * 0.055f, jarTop + jarH * 0.28f), size = Size(w * 0.115f, h * 0.095f))
                    drawOval(furShade, topLeft = Offset(jarLeft + jarW - w * 0.06f, jarTop + jarH * 0.30f), size = Size(w * 0.125f, h * 0.105f))
                    drawOval(furColor, topLeft = Offset(jarLeft + jarW - w * 0.06f, jarTop + jarH * 0.28f), size = Size(w * 0.115f, h * 0.095f))
                }
            }

            if (showPercentPill) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 2.dp)
                        .background(CatnipColors.BgDeep.copy(alpha = 0.94f), RoundedCornerShape(50))
                        .border(1.dp, potionColor.copy(alpha = 0.85f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = when {
                            isListeningMic -> "🎤 ฟังอยู่..."
                            stage == CatnipMoodStage.KO_EMPTY -> "เอื้อ! ${(clamped * 100).roundToInt()}%"
                            stage == CatnipMoodStage.OVERFLOWING -> "ล้น! ${(clamped * 100).roundToInt()}%"
                            else -> "${(clamped * 100).roundToInt()}%"
                        },
                        color = if (isListeningMic) CatnipColors.CatnipViolet else potionColor,
                        fontSize = (size.value * 0.105f).coerceIn(10f, 14f).sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawDizzySpiralEye(
    center: Offset,
    radius: Float,
    angleDeg: Float,
    color: Color
) {
    drawCircle(color = Color.White, radius = radius * 1.05f, center = center)
    rotate(degrees = angleDeg, pivot = center) {
        val spiral = Path()
        val turns = 2.1f
        val points = 32
        for (i in 0..points) {
            val t = i.toFloat() / points
            val r = radius * 0.88f * t
            val theta = t * turns * 2f * PI.toFloat()
            val x = center.x + cos(theta) * r
            val y = center.y + sin(theta) * r
            if (i == 0) spiral.moveTo(x, y) else spiral.lineTo(x, y)
        }
        drawPath(
            path = spiral,
            color = color,
            style = Stroke(width = (radius * 0.22f).coerceAtLeast(1.8f), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawXEye(center: Offset, r: Float, color: Color) {
    drawCircle(color = Color.White, radius = r * 1.15f, center = center)
    val stroke = (r * 0.34f).coerceAtLeast(2.2f)
    drawLine(color, Offset(center.x - r * 0.65f, center.y - r * 0.65f), Offset(center.x + r * 0.65f, center.y + r * 0.65f), strokeWidth = stroke, cap = StrokeCap.Round)
    drawLine(color, Offset(center.x + r * 0.65f, center.y - r * 0.65f), Offset(center.x - r * 0.65f, center.y + r * 0.65f), strokeWidth = stroke, cap = StrokeCap.Round)
}

private fun DrawScope.drawSweatDrop(center: Offset, size: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - size)
        quadraticTo(center.x + size * 0.85f, center.y + size * 0.2f, center.x, center.y + size * 0.85f)
        quadraticTo(center.x - size * 0.85f, center.y + size * 0.2f, center.x, center.y - size)
        close()
    }
    drawPath(path, color = color)
}

private fun DrawScope.drawCatnipLeaf(center: Offset, size: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - size * 0.7f)
        quadraticTo(center.x + size * 0.75f, center.y - size * 0.1f, center.x, center.y + size * 0.65f)
        quadraticTo(center.x - size * 0.75f, center.y - size * 0.1f, center.x, center.y - size * 0.7f)
        close()
    }
    drawPath(path, color = color)
    drawLine(
        color = Color.White.copy(alpha = 0.45f),
        start = Offset(center.x, center.y - size * 0.35f),
        end = Offset(center.x, center.y + size * 0.45f),
        strokeWidth = (size * 0.12f).coerceAtLeast(1.2f)
    )
}
