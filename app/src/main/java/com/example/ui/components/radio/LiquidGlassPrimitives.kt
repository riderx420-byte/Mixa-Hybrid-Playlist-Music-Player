package com.example.ui.components.radio

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.components.glass.LiquidGlassSpec
import com.example.ui.components.glass.liquidGlassSurface
import com.example.ui.theme.MixaHapticKind
import com.example.ui.theme.MixaHaptics

/**
 * Apple iOS 26 Liquid Glass floating capsule control.
 * Renders a translucent optical pill with directional specular rim highlights,
 * top-edge refraction sheen, and high-contrast legibility in both Dark and Light themes.
 */
@Composable
fun LiquidGlassPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    accentTint: Color = Color.White,
    hapticKind: MixaHapticKind = MixaHapticKind.TAP,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
    shape: Shape = CircleShape,
    content: @Composable RowScope.() -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val spec = if (selected) LiquidGlassSpec.ChipSelected else LiquidGlassSpec.ChipUnselected
    val contentColor = when {
        !enabled -> Color.White.copy(alpha = 0.36f)
        selected -> Color.White
        else -> Color.White.copy(alpha = 0.80f)
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .liquidGlassSurface(
                spec = spec,
                cornerRadius = 999.dp,
                isPressed = isPressed && enabled,
                isSelected = selected && enabled,
                elevation = if (selected) 8.dp else 4.dp
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(color = Color.White)
            ) {
                MixaHaptics.perform(view, hapticKind)
                onClick()
            }
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = content
            )
        }
    }
}

/**
 * Translucent optical Liquid Glass radio deck shell whose directional specular light sheen
 * dynamically sweeps across the beveled glass edge as the Cover Flow card tilts.
 */
@Composable
fun LiquidGlassDeckContainer(
    spec: RadioVisualSpec,
    isDark: Boolean,
    sheenShift: Float,
    isActiveOnAir: Boolean,
    cornerRadius: Dp = 26.dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val clampedShift = sheenShift.coerceIn(-1f, 1f)

    val topGlass = if (isDark) spec.darkGlassTop.copy(alpha = 0.88f) else spec.lightGlassTop.copy(alpha = 0.90f)
    val bottomGlass = if (isDark) spec.darkGlassBottom.copy(alpha = 0.94f) else spec.lightGlassBottom.copy(alpha = 0.94f)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(topGlass, bottomGlass),
                    start = Offset(0f, 0f),
                    end = Offset(0f, Float.POSITIVE_INFINITY)
                )
            )
            .drawWithContent {
                val radiusPx = cornerRadius.toPx()

                // Ambient chromatic refraction bleeding softly into the glass body
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            spec.accentPrimary.copy(alpha = if (isActiveOnAir) 0.24f else 0.14f),
                            spec.accentSecondary.copy(alpha = if (isActiveOnAir) 0.12f else 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(
                            x = size.width * (0.5f - clampedShift * 0.28f),
                            y = size.height * 0.22f
                        ),
                        radius = size.maxDimension * 0.85f
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )

                drawContent()

                // Angle-reactive diagonal optical glass sheen sweeping as user swipes
                val sweepCenterX = size.width * (0.34f - clampedShift * 0.42f)
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (isDark) 0.14f else 0.44f),
                            Color.White.copy(alpha = if (isDark) 0.03f else 0.10f),
                            Color.Transparent
                        ),
                        start = Offset(sweepCenterX - size.width * 0.45f, 0f),
                        end = Offset(sweepCenterX + size.width * 0.45f, size.height * 0.62f)
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )

                // Top specular dome rim highlight
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.20f else 0.55f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.24f
                    ),
                    topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                    size = Size(size.width - 2.dp.toPx(), size.height * 0.24f),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )

                // Outer luminous Liquid Glass bevel stroke (shifts angle with tilt)
                val rimStart = Offset(size.width * (0.15f - clampedShift * 0.15f), 0f)
                val rimEnd = Offset(size.width * (0.85f - clampedShift * 0.15f), size.height)
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.58f else 0.96f),
                            spec.accentPrimary.copy(alpha = if (isActiveOnAir) 0.62f else 0.26f),
                            Color.White.copy(alpha = if (isDark) 0.16f else 0.38f),
                            spec.accentSecondary.copy(alpha = if (isActiveOnAir) 0.48f else 0.20f)
                        ),
                        start = rimStart,
                        end = rimEnd
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = if (isActiveOnAir) 1.5.dp.toPx() else 1.1.dp.toPx())
                )
            },
        content = content
    )
}
