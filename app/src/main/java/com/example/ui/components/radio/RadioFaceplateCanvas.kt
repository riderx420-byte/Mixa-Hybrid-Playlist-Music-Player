package com.example.ui.components.radio

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders one of six bespoke procedural Liquid Glass radio instrument faceplates matched to the
 * station's channel name and genre. Live meters/waves animate strictly while [isLivePlaying] is
 * true so idle/previewing cards consume zero animation overhead.
 */
@Composable
fun RadioFaceplateCanvas(
    spec: RadioVisualSpec,
    isDark: Boolean,
    isLivePlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val phase: Float = if (isLivePlaying) {
        val transition = rememberInfiniteTransition(label = "radio_faceplate_live")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radio_phase"
        )
        animated
    } else {
        0f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val cornerPx = 16.dp.toPx()

        // Recessed optical glass instrument bay
        val recessTop = if (isDark) Color.Black.copy(alpha = 0.44f) else Color.White.copy(alpha = 0.52f)
        val recessBottom = if (isDark) Color.Black.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.05f)
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(recessTop, recessBottom)),
            cornerRadius = CornerRadius(cornerPx, cornerPx)
        )

        when (spec.kind) {
            RadioArchetypeKind.JAZZ_TUBE -> drawJazzTubeFaceplate(spec, isDark, isLivePlaying, phase)
            RadioArchetypeKind.SYNTH_VFD -> drawSynthVfdFaceplate(spec, isDark, isLivePlaying, phase)
            RadioArchetypeKind.CLASSICAL_HALL -> drawClassicalHallFaceplate(spec, isDark, isLivePlaying, phase)
            RadioArchetypeKind.SPACE_PRISM -> drawSpacePrismFaceplate(spec, isDark, isLivePlaying, phase)
            RadioArchetypeKind.ANALOG_FM -> drawAnalogFmFaceplate(spec, isDark, isLivePlaying, phase)
            RadioArchetypeKind.REFERENCE_DAC -> drawReferenceDacFaceplate(spec, isDark, isLivePlaying, phase)
        }

        // Inner glass lens cover reflection over the instrument bay
        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.13f else 0.42f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = size.height * 0.42f
            ),
            cornerRadius = CornerRadius(cornerPx, cornerPx)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = if (isDark) 0.18f else 0.65f),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = 0.9.dp.toPx())
        )
    }
}

private fun DrawScope.drawJazzTubeFaceplate(
    spec: RadioVisualSpec,
    isDark: Boolean,
    isLivePlaying: Boolean,
    phase: Float
) {
    val w = size.width
    val h = size.height

    // Warm vacuum-tube glow domes flanking left & right
    val tubeAlpha = if (isLivePlaying) 0.36f + 0.08f * sin(phase * 2f) else 0.20f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(spec.accentSecondary.copy(alpha = tubeAlpha), Color.Transparent),
            center = Offset(w * 0.09f, h * 0.5f),
            radius = h * 0.62f
        ),
        radius = h * 0.62f,
        center = Offset(w * 0.09f, h * 0.5f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(spec.accentSecondary.copy(alpha = tubeAlpha), Color.Transparent),
            center = Offset(w * 0.91f, h * 0.5f),
            radius = h * 0.62f
        ),
        radius = h * 0.62f,
        center = Offset(w * 0.91f, h * 0.5f)
    )

    // Twin analog VU meter windows
    val centers = listOf(w * 0.30f, w * 0.70f)
    val arcRadius = minOf(w * 0.21f, h * 0.62f)
    val pivotY = h * 0.86f
    val tickBaseColor = if (isDark) spec.accentPrimary else Color(0xFF7B4A10)

    centers.forEachIndexed { meterIdx, cx ->
        // Warm illuminated meter face glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    spec.accentPrimary.copy(alpha = if (isLivePlaying) 0.24f else 0.12f),
                    Color.Transparent
                ),
                center = Offset(cx, h * 0.55f),
                radius = arcRadius * 1.15f
            ),
            radius = arcRadius * 1.15f,
            center = Offset(cx, h * 0.55f)
        )

        // Graduated VU arc ticks (-140 deg to -40 deg)
        val tickCount = 9
        for (i in 0..tickCount) {
            val frac = i / tickCount.toFloat()
            val angleDeg = -142f + frac * 104f
            val rad = Math.toRadians(angleDeg.toDouble())
            val innerR = arcRadius * if (i % 2 == 0) 0.78f else 0.85f
            val outerR = arcRadius * 0.98f
            val isPeakZone = i >= 7
            val tickColor = if (isPeakZone) spec.accentSecondary else tickBaseColor.copy(alpha = 0.78f)
            drawLine(
                color = tickColor,
                start = Offset(cx + (cos(rad) * innerR).toFloat(), pivotY + (sin(rad) * innerR).toFloat()),
                end = Offset(cx + (cos(rad) * outerR).toFloat(), pivotY + (sin(rad) * outerR).toFloat()),
                strokeWidth = (if (i % 2 == 0) 1.8.dp else 1.1.dp).toPx(),
                cap = StrokeCap.Round
            )
        }

        // Swaying analog VU needle
        val sway = if (isLivePlaying) {
            val offsetPhase = phase * (if (meterIdx == 0) 2f else 3f) + meterIdx * 1.4f
            0.52f + 0.28f * sin(offsetPhase) + 0.12f * cos(phase * 5f + meterIdx)
        } else {
            0.22f + spec.dialFraction * 0.18f
        }.coerceIn(0.08f, 0.92f)

        val needleDeg = -140f + sway * 100f
        val needleRad = Math.toRadians(needleDeg.toDouble())
        val needleLen = arcRadius * 0.90f
        drawLine(
            color = if (isDark) Color(0xFFFFF3DC) else Color(0xFF3E2208),
            start = Offset(cx, pivotY),
            end = Offset(cx + (cos(needleRad) * needleLen).toFloat(), pivotY + (sin(needleRad) * needleLen).toFloat()),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(
            color = spec.accentPrimary,
            radius = 3.5.dp.toPx(),
            center = Offset(cx, pivotY)
        )
    }
}

private fun DrawScope.drawSynthVfdFaceplate(
    spec: RadioVisualSpec,
    isDark: Boolean,
    isLivePlaying: Boolean,
    phase: Float
) {
    val w = size.width
    val h = size.height

    // Subtle retro synth horizon grid
    val gridColor = spec.accentSecondary.copy(alpha = if (isDark) 0.18f else 0.14f)
    for (row in 1..3) {
        val y = h * (0.28f + row * 0.20f)
        drawLine(
            color = gridColor,
            start = Offset(w * 0.06f, y),
            end = Offset(w * 0.94f, y),
            strokeWidth = 0.8.dp.toPx()
        )
    }

    // 12-band Vacuum Fluorescent Display (VFD) segmented equalizer bars
    val bandCount = 12
    val segmentCount = 7
    val padX = w * 0.08f
    val padY = h * 0.16f
    val usableW = w - padX * 2f
    val usableH = h - padY * 2f
    val gapX = 4.dp.toPx()
    val colW = (usableW - gapX * (bandCount - 1)) / bandCount
    val gapY = 2.5.dp.toPx()
    val segH = (usableH - gapY * (segmentCount - 1)) / segmentCount

    for (b in 0 until bandCount) {
        val x = padX + b * (colW + gapX)
        val staticEnvelope = 0.35f + 0.45f * sin((b + spec.dialFraction * 6f) * 0.65f).let { (it + 1f) * 0.5f }
        val level = if (isLivePlaying) {
            val wave = sin(phase * 2f + b * 0.72f) * 0.34f + cos(phase * 3f - b * 0.45f) * 0.22f
            (0.48f + wave).coerceIn(0.18f, 1.0f)
        } else {
            staticEnvelope.coerceIn(0.22f, 0.78f)
        }
        val activeSegments = (level * segmentCount).toInt().coerceIn(1, segmentCount)

        for (s in 0 until segmentCount) {
            val y = h - padY - (s + 1) * segH - s * gapY
            val isLit = s < activeSegments
            val segColor = when {
                !isLit -> if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.07f)
                s >= segmentCount - 2 -> spec.accentSecondary
                s >= segmentCount - 4 -> Color(0xFF9D6BFF)
                else -> spec.accentPrimary
            }
            drawRoundRect(
                color = segColor,
                topLeft = Offset(x, y),
                size = Size(colW, segH),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}

private fun DrawScope.drawClassicalHallFaceplate(
    spec: RadioVisualSpec,
    isDark: Boolean,
    isLivePlaying: Boolean,
    phase: Float
) {
    val center = Offset(size.width * 0.5f, size.height * 0.52f)
    val maxR = minOf(size.width * 0.38f, size.height * 0.44f)
    val ringTint = if (isDark) spec.accentPrimary else Color(0xFF8B6A2B)

    // Soft architectural stage glow
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(spec.accentPrimary.copy(alpha = if (isLivePlaying) 0.24f else 0.14f), Color.Transparent),
            center = center,
            radius = maxR * 1.45f
        ),
        radius = maxR * 1.45f,
        center = center
    )

    // Concentric acoustic resonance rings
    val pulse = if (isLivePlaying) (sin(phase) + 1f) * 0.5f else 0.25f
    listOf(0.42f, 0.68f, 0.94f).forEachIndexed { idx, ratio ->
        val animatedR = maxR * (ratio + (if (isLivePlaying) pulse * 0.06f * (idx + 1) else 0f))
        drawCircle(
            color = ringTint.copy(alpha = 0.55f - idx * 0.14f),
            radius = animatedR,
            center = center,
            style = Stroke(width = (1.5f - idx * 0.3f).dp.toPx())
        )
    }

    // Fine engraved acoustic compass ticks around outer perimeter
    val tickTotal = 24
    for (i in 0 until tickTotal) {
        val angle = (i * (360f / tickTotal)) * (PI / 180.0)
        val major = i % 3 == 0
        val inner = maxR * if (major) 0.82f else 0.89f
        val outer = maxR * 1.04f
        drawLine(
            color = ringTint.copy(alpha = if (major) 0.72f else 0.32f),
            start = Offset(center.x + (cos(angle) * inner).toFloat(), center.y + (sin(angle) * inner).toFloat()),
            end = Offset(center.x + (cos(angle) * outer).toFloat(), center.y + (sin(angle) * outer).toFloat()),
            strokeWidth = (if (major) 1.4.dp else 0.8.dp).toPx(),
            cap = StrokeCap.Round
        )
    }

    // Center crystal acoustic jewel
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.85f), spec.accentPrimary),
            center = Offset(center.x - 2.dp.toPx(), center.y - 2.dp.toPx()),
            radius = 8.dp.toPx()
        ),
        radius = 6.dp.toPx(),
        center = center
    )
}

private fun DrawScope.drawSpacePrismFaceplate(
    spec: RadioVisualSpec,
    isDark: Boolean,
    isLivePlaying: Boolean,
    phase: Float
) {
    val w = size.width
    val h = size.height
    val midY = h * 0.52f

    // Aurora radial refraction bloom
    val orbX = w * (0.5f + (if (isLivePlaying) sin(phase) * 0.16f else (spec.dialFraction - 0.5f) * 0.3f))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                spec.accentPrimary.copy(alpha = if (isLivePlaying) 0.34f else 0.22f),
                spec.accentSecondary.copy(alpha = 0.12f),
                Color.Transparent
            ),
            center = Offset(orbX, midY),
            radius = h * 0.78f
        ),
        radius = h * 0.78f,
        center = Offset(orbX, midY)
    )

    // Three layered luminous orbital wave ribbons
    val waveConfigs = listOf(
        Triple(spec.accentPrimary, 0.26f, 1.0f),
        Triple(spec.accentSecondary, 0.18f, 1.45f),
        Triple(if (isDark) Color.White.copy(alpha = 0.65f) else spec.accentPrimary.copy(alpha = 0.7f), 0.12f, 2.0f)
    )
    waveConfigs.forEachIndexed { idx, (color, ampFactor, freq) ->
        val path = Path()
        val steps = 36
        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val x = w * 0.06f + t * (w * 0.88f)
            val envelope = sin(t * PI).toFloat()
            val angle = t * (2.0 * PI * freq).toFloat() + phase * (idx + 1) * 0.5f + idx * 1.1f
            val y = midY + sin(angle) * (h * ampFactor) * envelope
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = color.copy(alpha = if (isLivePlaying) 0.86f else 0.58f),
            style = Stroke(width = (2.1f - idx * 0.45f).dp.toPx(), cap = StrokeCap.Round)
        )
    }

    // Floating refraction starlight beads
    val beadPositions = listOf(0.22f to 0.30f, 0.76f to 0.34f, 0.62f to 0.74f)
    beadPositions.forEachIndexed { i, (bx, by) ->
        val driftY = if (isLivePlaying) sin(phase + i * 2f) * 3.dp.toPx() else 0f
        drawCircle(
            color = if (i % 2 == 0) spec.accentPrimary else Color.White.copy(alpha = 0.85f),
            radius = (2.4f - i * 0.4f).dp.toPx(),
            center = Offset(w * bx, h * by + driftY)
        )
    }
}

private fun DrawScope.drawAnalogFmFaceplate(
    spec: RadioVisualSpec,
    isDark: Boolean,
    isLivePlaying: Boolean,
    phase: Float
) {
    val w = size.width
    val h = size.height
    val padX = w * 0.08f
    val dialW = w - padX * 2f
    val railY = h * 0.56f

    // Brushed metallic glass horizontal track
    val railColor = if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.20f)
    drawLine(
        color = railColor,
        start = Offset(padX, railY),
        end = Offset(w - padX, railY),
        strokeWidth = 1.3.dp.toPx(),
        cap = StrokeCap.Round
    )

    // Graduated FM frequency ruler ticks (88..108 MHz)
    val totalTicks = 28
    for (i in 0..totalTicks) {
        val t = i / totalTicks.toFloat()
        val x = padX + t * dialW
        val isMajor = i % 4 == 0
        val tickH = (if (isMajor) 14.dp else 7.dp).toPx()
        drawLine(
            color = if (isMajor) {
                if (isDark) Color.White.copy(alpha = 0.72f) else Color(0xFF283044)
            } else {
                if (isDark) Color.White.copy(alpha = 0.28f) else Color(0xFF283044).copy(alpha = 0.35f)
            },
            start = Offset(x, railY - tickH),
            end = Offset(x, railY + (if (isMajor) 6.dp else 3.dp).toPx()),
            strokeWidth = (if (isMajor) 1.5.dp else 0.9.dp).toPx(),
            cap = StrokeCap.Round
        )
    }

    // Glowing coral FM tuning needle
    val microDrift = if (isLivePlaying) sin(phase * 2f) * 0.008f else 0f
    val needleX = padX + ((spec.dialFraction + microDrift).coerceIn(0.08f, 0.92f)) * dialW
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(spec.accentPrimary.copy(alpha = if (isLivePlaying) 0.44f else 0.24f), Color.Transparent),
            center = Offset(needleX, railY - 4.dp.toPx()),
            radius = 22.dp.toPx()
        ),
        radius = 22.dp.toPx(),
        center = Offset(needleX, railY - 4.dp.toPx())
    )
    drawLine(
        color = spec.accentPrimary,
        start = Offset(needleX, h * 0.16f),
        end = Offset(needleX, h * 0.84f),
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color.White,
        radius = 2.6.dp.toPx(),
        center = Offset(needleX, railY)
    )

    // Stereo signal lock bars in top-right corner
    for (b in 0 until 5) {
        val barH = (4 + b * 2.2f).dp.toPx()
        val bx = w - padX - (5 - b) * 5.dp.toPx()
        val lit = if (isLivePlaying) true else b < 3
        drawLine(
            color = if (lit) spec.accentPrimary.copy(alpha = 0.85f) else railColor,
            start = Offset(bx, h * 0.24f),
            end = Offset(bx, h * 0.24f - barH * 0.65f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawReferenceDacFaceplate(
    spec: RadioVisualSpec,
    isDark: Boolean,
    isLivePlaying: Boolean,
    phase: Float
) {
    val w = size.width
    val h = size.height
    val padX = w * 0.08f
    val barWidth = w - padX * 2f

    // Precision L / R horizontal audiophile dB meters
    val rowsY = listOf(h * 0.34f, h * 0.62f)
    val barHeight = 8.dp.toPx()
    val trackColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.09f)

    rowsY.forEachIndexed { idx, cy ->
        val top = cy - barHeight / 2f
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(padX, top),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
        )

        val level = if (isLivePlaying) {
            val wave = sin(phase * (2f + idx) + idx * 1.3f) * 0.18f + cos(phase * 4f - idx) * 0.09f
            (0.68f + wave).coerceIn(0.28f, 0.94f)
        } else {
            0.34f + spec.dialFraction * 0.22f
        }

        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(spec.accentSecondary, spec.accentPrimary, Color(0xFFFFD166)),
                startX = padX,
                endX = padX + barWidth
            ),
            topLeft = Offset(padX, top),
            size = Size(barWidth * level, barHeight),
            cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)
        )
    }

    // Micro-etched calibration scale between the stereo meters
    val scaleY = h * 0.48f
    val tickCount = 20
    val tickColor = if (isDark) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.25f)
    for (i in 0..tickCount) {
        val x = padX + (i / tickCount.toFloat()) * barWidth
        val major = i % 5 == 0
        drawLine(
            color = if (major) spec.accentPrimary.copy(alpha = 0.72f) else tickColor,
            start = Offset(x, scaleY - (if (major) 3.dp else 1.5.dp).toPx()),
            end = Offset(x, scaleY + (if (major) 3.dp else 1.5.dp).toPx()),
            strokeWidth = (if (major) 1.3.dp else 0.8.dp).toPx(),
            cap = StrokeCap.Round
        )
    }

    // Subtle DAC clock-lock pulse indicator at bottom
    val lockAlpha = if (isLivePlaying) 0.55f + 0.35f * sin(phase * 2f) else 0.32f
    drawLine(
        brush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, spec.accentPrimary.copy(alpha = lockAlpha), Color.Transparent)
        ),
        start = Offset(w * 0.18f, h * 0.82f),
        end = Offset(w * 0.82f, h * 0.82f),
        strokeWidth = 1.6.dp.toPx(),
        cap = StrokeCap.Round
    )
}
