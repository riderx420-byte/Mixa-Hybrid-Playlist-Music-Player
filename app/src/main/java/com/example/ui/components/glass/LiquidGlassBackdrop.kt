package com.example.ui.components.glass

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.IntSize
import com.example.ui.theme.LocalSonoraTokens
import kotlin.math.cos
import kotlin.math.sin

/**
 * API-agnostic handle for the AGSL bevel shader (backed by [LiquidGlassApi33] on Android 13+).
 */
internal interface LiquidGlassBevelShaderHandle {
    fun buildBrush(
        width: Float,
        height: Float,
        cornerRadiusPx: Float,
        bezelPx: Float,
        fresnelIntensity: Float,
        fresnelPower: Float,
        glareIntensity: Float,
        glareAngleRad: Float,
        dispersionStrength: Float,
        pressBoost: Float,
        selectBoost: Float,
        lightX: Float,
        lightY: Float,
        motionEnergy: Float,
        touchX: Float,
        touchY: Float,
        hasTouch: Float
    ): Brush
}

/**
 * API-agnostic handle for the AGSL convex lens distortion shader (backed by [LiquidGlassApi33] on Android 13+).
 */
internal interface LiquidGlassLensShaderHandle {
    fun buildRenderEffect(
        width: Float,
        height: Float,
        cornerRadiusPx: Float,
        refractionStrength: Float,
        chromaticSplit: Float,
        activeFocus: Float
    ): androidx.compose.ui.graphics.RenderEffect
}

/**
 * Live backdrop capture handle used by floating Liquid Glass buttons and docks to apply
 * real optical convex lens distortion (and RGB chromatic refraction when selected/touched)
 * to app elements positioned directly behind the glass.
 *
 * Uses volatile fields (never Compose `mutableStateOf` written inside draw phases) to avoid
 * invalidation loops or snapshot write exceptions during draw.
 */
@Stable
class LiquidGlassBackdropState(
    val graphicsLayer: GraphicsLayer?,
    val isTranslucentHostPresent: Boolean = true
) {
    @Volatile
    var hostRootTopLeft: Offset = Offset.Zero

    @Volatile
    var hostSize: IntSize = IntSize.Zero

    @Volatile
    var isRecorded: Boolean = false

    @Volatile
    var isRecordingNow: Boolean = false
}

val LocalLiquidGlassBackdrop = compositionLocalOf<LiquidGlassBackdropState?> { null }

/**
 * Separates a screen or container into:
 * 1. `backdropContent` — on Android 12+ (API 31+), recorded into a GPU [GraphicsLayer] with
 *    [LocalLiquidGlassBackdrop] set to `null` (preventing recursive sampling). On Android 7–11
 *    (API 24–30, including Android 10), renders directly without offscreen `RenderNode` capture
 *    so HWUI/GraphicsLayerV29 never encounters nested-recording crashes while still allowing
 *    translucent floating glass buttons to reveal underlying content smoothly.
 * 2. `overlayContent` — floating Liquid Glass buttons, filter bars, or docks that refract
 *    `backdropContent` as elements scroll or animate behind them.
 */
@Composable
fun LiquidGlassBackdropHost(
    modifier: Modifier = Modifier,
    backdropContent: @Composable BoxScope.() -> Unit,
    overlayContent: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalSonoraTokens.current
    val glassEnabled = tokens.glassmorphismEnabled
    val supportsGpuBackdropCapture = glassEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val graphicsLayer = if (supportsGpuBackdropCapture) rememberGraphicsLayer() else null
    val backdropState = remember(graphicsLayer, glassEnabled) {
        LiquidGlassBackdropState(graphicsLayer = graphicsLayer, isTranslucentHostPresent = glassEnabled)
    }

    Box(modifier = modifier) {
        CompositionLocalProvider(LocalLiquidGlassBackdrop provides null) {
            val backdropModifier = if (graphicsLayer != null) {
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        backdropState.hostRootTopLeft = coords.positionInRoot()
                        backdropState.hostSize = coords.size
                    }
                    .drawWithContent {
                        if (size.width >= 2f && size.height >= 2f && !backdropState.isRecordingNow) {
                            backdropState.isRecordingNow = true
                            val recorded = runCatching {
                                graphicsLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                true
                            }.getOrDefault(false)
                            backdropState.isRecordingNow = false
                            backdropState.isRecorded = recorded
                            if (recorded) {
                                runCatching {
                                    drawLayer(graphicsLayer)
                                }.onFailure {
                                    backdropState.isRecorded = false
                                    drawContent()
                                }
                            } else {
                                drawContent()
                            }
                        } else {
                            drawContent()
                        }
                    }
            } else {
                Modifier.fillMaxSize()
            }

            Box(
                modifier = backdropModifier,
                content = backdropContent
            )
        }

        CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdropState) {
            Box(
                modifier = Modifier.fillMaxSize(),
                content = overlayContent
            )
        }
    }
}

/**
 * Pure-black app background with subtle, refined music-reactive ambient light pools.
 * Completely dark `#000000` when paused; when music is playing, soft atmospheric light
 * blooms gently breathe and drift in sync with real-time bass, treble, and beat energy.
 */
@Composable
fun LiquidGlassMusicAmbientBackground(
    modifier: Modifier = Modifier
) {
    val tokens = LocalSonoraTokens.current
    val bgColor = MaterialTheme.colorScheme.background
    val lightState = LocalLiquidGlassLight.current

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(if (tokens.glassmorphismEnabled && tokens.isDark) Color.Black else bgColor)

        if (!tokens.glassmorphismEnabled) return@Canvas
        val musicPresence = lightState.musicPresenceState.floatValue
        if (musicPresence <= 0.004f || size.width <= 1f || size.height <= 1f) return@Canvas

        val bass = lightState.musicBassState.floatValue
        val treble = lightState.musicTrebleState.floatValue
        val beat = lightState.musicBeatState.floatValue
        val phase = lightState.musicPhaseState.floatValue
        val maxDim = size.maxDimension.coerceAtLeast(1f)

        // 1. Upper-left deep cool-indigo / pearl bloom breathing subtly with bass
        val orb1X = size.width * (0.24f + 0.08f * cos(phase * 0.7f))
        val orb1Y = size.height * (0.18f + 0.05f * sin(phase * 0.55f))
        val orb1Radius = maxDim * (0.48f + 0.12f * bass + 0.05f * beat)
        val orb1Alpha = musicPresence * (0.045f + 0.085f * bass + 0.045f * beat).coerceAtMost(0.17f)
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0xFF4F6BFF).copy(alpha = orb1Alpha),
                0.42f to Color(0xFF38BDF8).copy(alpha = orb1Alpha * 0.42f),
                1.0f to Color.Transparent,
                center = Offset(orb1X, orb1Y),
                radius = orb1Radius
            ),
            radius = orb1Radius,
            center = Offset(orb1X, orb1Y)
        )

        // 2. Mid-right refined warm-crimson / amethyst shimmer reacting subtly to treble
        val orb2X = size.width * (0.80f - 0.07f * sin(phase * 0.62f))
        val orb2Y = size.height * (0.46f + 0.06f * cos(phase * 0.48f))
        val orb2Radius = maxDim * (0.44f + 0.10f * treble)
        val orb2Alpha = musicPresence * (0.038f + 0.072f * treble + 0.030f * beat).coerceAtMost(0.14f)
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0xFFFF3B6B).copy(alpha = orb2Alpha),
                0.45f to Color(0xFFA855F7).copy(alpha = orb2Alpha * 0.36f),
                1.0f to Color.Transparent,
                center = Offset(orb2X, orb2Y),
                radius = orb2Radius
            ),
            radius = orb2Radius,
            center = Offset(orb2X, orb2Y)
        )

        // 3. Lower-center soft emerald-pearl horizon glow right behind the persistent Now Playing dock
        val orb3X = size.width * (0.50f + 0.09f * sin(phase * 0.85f))
        val orb3Y = size.height * 0.90f
        val orb3Radius = maxDim * (0.46f + 0.11f * bass + 0.06f * beat)
        val orb3Alpha = musicPresence * (0.042f + 0.075f * bass + 0.055f * beat).coerceAtMost(0.16f)
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color.White.copy(alpha = orb3Alpha * 0.95f),
                0.32f to Color(0xFF34D399).copy(alpha = orb3Alpha * 0.45f),
                0.68f to Color(0xFF38BDF8).copy(alpha = orb3Alpha * 0.20f),
                1.0f to Color.Transparent,
                center = Offset(orb3X, orb3Y),
                radius = orb3Radius
            ),
            radius = orb3Radius,
            center = Offset(orb3X, orb3Y)
        )
    }
}
