package com.example.ui.components.glass

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.player.AudioReactiveTelemetry
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.MixaHapticKind
import com.example.ui.theme.MixaHaptics
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Shared real-time motion light & live PCM music reactivity state for Liquid Glass surfaces.
 *
 * Driven without causing Compose recompositions (read strictly in draw phases):
 * 1. Device tilt / movement via `Sensor.TYPE_GRAVITY` (fallback `TYPE_ACCELEROMETER`).
 * 2. Screen touch / scroll / drag movement via a non-consuming `PointerEventPass.Initial` observer.
 * 3. Real-time ExoPlayer PCM audio energy (`AudioReactiveTelemetry`) for subtle music-reactive
 *    background lighting while a track is playing.
 */
@Stable
class LiquidGlassLightState {
    /** Normalized horizontal light position in [-1f, 1f] (consumed only by active/selected surfaces) */
    val lightXState = mutableFloatStateOf(-0.28f)

    /** Normalized vertical light position in [-1f, 1f] */
    val lightYState = mutableFloatStateOf(-0.34f)

    /** Dynamic rotational offset added to glare angle in degrees */
    val glareAngleOffsetDegState = mutableFloatStateOf(0f)

    /** Current movement intensity in [0f, 1f] */
    val motionEnergyState = mutableFloatStateOf(0.14f)

    /** Smooth playback presence [0f = paused/idle, 1f = actively playing] */
    val musicPresenceState = mutableFloatStateOf(0f)

    /** Smoothed live audio RMS loudness [0f, 1f] */
    val musicLevelState = mutableFloatStateOf(0f)

    /** Smoothed live audio sub/bass energy [0f, 1f] */
    val musicBassState = mutableFloatStateOf(0f)

    /** Smoothed live audio high/treble sparkle [0f, 1f] */
    val musicTrebleState = mutableFloatStateOf(0f)

    /** Smoothed live musical transient / beat pulse [0f, 1f] */
    val musicBeatState = mutableFloatStateOf(0f)

    /** Gentle continuous phase drift (radians) that only advances while playing */
    val musicPhaseState = mutableFloatStateOf(0f)

    @Volatile
    internal var targetX: Float = -0.28f

    @Volatile
    internal var targetY: Float = -0.34f

    @Volatile
    internal var targetEnergy: Float = 0.14f

    private var lastGx = 0f
    private var lastGy = 0f
    private var hasGravitySample = false

    fun onGravitySample(gx: Float, gy: Float) {
        val normX = (-gx / 6.2f).coerceIn(-1f, 1f)
        val normY = ((gy - 4.2f) / 6.2f).coerceIn(-1f, 1f)
        if (hasGravitySample) {
            val delta = hypot(gx - lastGx, gy - lastGy)
            if (delta > 0.045f) {
                targetEnergy = (targetEnergy + (delta * 0.42f)).coerceIn(0.14f, 1f)
            }
        } else {
            hasGravitySample = true
        }
        lastGx = gx
        lastGy = gy
        targetX = (targetX * 0.55f + normX * 0.45f).coerceIn(-1f, 1f)
        targetY = (targetY * 0.55f + normY * 0.45f).coerceIn(-1f, 1f)
    }

    fun onPointerMotion(normX: Float, normY: Float, speedPx: Float) {
        targetX = normX.coerceIn(-1f, 1f)
        targetY = normY.coerceIn(-1f, 1f)
        val impulse = (0.38f + (speedPx / 40f).coerceIn(0f, 0.62f))
        targetEnergy = maxOf(targetEnergy, impulse).coerceAtMost(1f)
    }

    internal fun step(dtSec: Float, isPlaying: Boolean) {
        // 1. Motion light integration (used only on selected/touched controls)
        val follow = (dtSec * 8.5f).coerceIn(0.06f, 0.35f)
        val nextX = lightXState.floatValue + (targetX - lightXState.floatValue) * follow
        val nextY = lightYState.floatValue + (targetY - lightYState.floatValue) * follow
        lightXState.floatValue = nextX
        lightYState.floatValue = nextY

        val angleDeg = Math.toDegrees(atan2(nextY.toDouble(), nextX.toDouble())).toFloat() * 0.42f
        glareAngleOffsetDegState.floatValue = angleDeg

        val decayedTarget = (targetEnergy - dtSec * 0.68f).coerceAtLeast(0.14f)
        targetEnergy = decayedTarget
        val energyLerp = (dtSec * 7.0f).coerceIn(0.05f, 0.32f)
        motionEnergyState.floatValue += (decayedTarget - motionEnergyState.floatValue) * energyLerp

        // 2. Real-time PCM music-reactive integration for subtle background lights
        val presenceTarget = if (isPlaying) 1f else 0f
        val presenceRate = if (isPlaying) 3.0f else 2.2f
        val nextPresence = (musicPresenceState.floatValue +
            (presenceTarget - musicPresenceState.floatValue) * (dtSec * presenceRate).coerceIn(0.03f, 0.25f))
            .coerceIn(0f, 1f)
        musicPresenceState.floatValue = if (nextPresence < 0.002f && !isPlaying) 0f else nextPresence

        val nowElapsed = SystemClock.elapsedRealtime()
        val hasFreshPcm = isPlaying &&
            AudioReactiveTelemetry.lastSampleElapsedMs > 0L &&
            (nowElapsed - AudioReactiveTelemetry.lastSampleElapsedMs) < 500L

        val targetLevel = when {
            hasFreshPcm -> AudioReactiveTelemetry.rmsLevel
            isPlaying -> 0.16f
            else -> 0f
        }
        val targetBass = when {
            hasFreshPcm -> AudioReactiveTelemetry.bassEnergy
            isPlaying -> 0.18f
            else -> 0f
        }
        val targetTreble = when {
            hasFreshPcm -> AudioReactiveTelemetry.trebleEnergy
            isPlaying -> 0.14f
            else -> 0f
        }
        val targetBeat = if (hasFreshPcm) AudioReactiveTelemetry.beatPulse else 0f

        val musicLerp = (dtSec * 9.5f).coerceIn(0.06f, 0.38f)
        val beatDecay = (dtSec * 6.5f).coerceIn(0.06f, 0.35f)
        musicLevelState.floatValue += (targetLevel - musicLevelState.floatValue) * musicLerp
        musicBassState.floatValue += (targetBass - musicBassState.floatValue) * musicLerp
        musicTrebleState.floatValue += (targetTreble - musicTrebleState.floatValue) * musicLerp
        musicBeatState.floatValue = if (targetBeat > musicBeatState.floatValue) {
            musicBeatState.floatValue + (targetBeat - musicBeatState.floatValue) * 0.55f
        } else {
            (musicBeatState.floatValue - beatDecay * 0.85f).coerceAtLeast(0f)
        }

        if (nextPresence > 0.01f) {
            val phaseSpeed = 0.28f + musicBassState.floatValue * 0.65f + musicBeatState.floatValue * 0.45f
            val nextPhase = (musicPhaseState.floatValue + dtSec * phaseSpeed) % (2.0 * PI).toFloat()
            musicPhaseState.floatValue = nextPhase
        } else if (!isPlaying && AudioReactiveTelemetry.lastSampleElapsedMs > 0L) {
            AudioReactiveTelemetry.reset()
        }
    }

    internal fun isNearlySettled(isPlaying: Boolean): Boolean {
        if (isPlaying || musicPresenceState.floatValue > 0.005f) return false
        return abs(targetX - lightXState.floatValue) < 0.004f &&
            abs(targetY - lightYState.floatValue) < 0.004f &&
            abs(targetEnergy - motionEnergyState.floatValue) < 0.004f &&
            motionEnergyState.floatValue <= 0.15f
    }
}

val LocalLiquidGlassLight = compositionLocalOf { LiquidGlassLightState() }

/**
 * Root provider attaching hardware tilt sensors, passive touch tracking, and live ExoPlayer
 * PCM music telemetry so active/selected Liquid Glass controls refract motion light while
 * background ambient lights breathe subtly with the playing music.
 */
@Composable
fun ProvideLiquidGlassMotionLight(
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val lightState = remember { LiquidGlassLightState() }
    val latestIsPlaying by rememberUpdatedState(isPlaying)

    DisposableEffect(context, lightState) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size >= 2) {
                    lightState.onGravitySample(event.values[0], event.values[1])
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (sensorManager != null && sensor != null) {
            runCatching {
                sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        onDispose {
            if (sensorManager != null && sensor != null) {
                runCatching { sensorManager.unregisterListener(listener) }
            }
        }
    }

    LaunchedEffect(lightState) {
        var lastTimeMs = System.currentTimeMillis()
        while (true) {
            val playing = latestIsPlaying
            val settled = lightState.isNearlySettled(playing)
            delay(if (settled) 64L else 16L)
            val nowMs = System.currentTimeMillis()
            val dtSec = ((nowMs - lastTimeMs).coerceIn(8L, 80L)) / 1000f
            lastTimeMs = nowMs
            lightState.step(dtSec, playing)
        }
    }

    CompositionLocalProvider(LocalLiquidGlassLight provides lightState) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .pointerInput(lightState) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull() ?: continue
                            val w = size.width.toFloat().coerceAtLeast(1f)
                            val h = size.height.toFloat().coerceAtLeast(1f)
                            val nx = ((change.position.x / w) * 2f - 1f).coerceIn(-1f, 1f)
                            val ny = ((change.position.y / h) * 2f - 1f).coerceIn(-1f, 1f)
                            val dx = change.position.x - change.previousPosition.x
                            val dy = change.position.y - change.previousPosition.y
                            val speed = hypot(dx, dy)
                            if (change.pressed || speed > 0.5f) {
                                lightState.onPointerMotion(nx, ny, speed)
                            }
                        }
                    }
                }
        ) {
            content()
        }
    }
}

/**
 * Optical Liquid Glass parameters modeled on `iyinchao/liquid-glass-studio`:
 * - Clean calm obsidian glass with static monochrome bevel on resting buttons (zero moving lights)
 * - Prominent 3-channel RGB chromatic aberration & reactive light on selected or touched buttons
 * - Real optical convex lens distortion of app elements positioned behind the button
 */
@Immutable
data class LiquidGlassSpec(
    val baseFillTop: Color = Color(0xD6121216),
    val baseFillBottom: Color = Color(0xEB050507),
    val lensTintTop: Color = Color(0x88121218),
    val lensTintBottom: Color = Color(0xA6050508),
    val bezelThicknessFraction: Float = 0.25f,
    val fresnelIntensity: Float = 0.48f,
    val fresnelPower: Float = 2.5f,
    val glareIntensity: Float = 0.42f,
    val glareAngleDeg: Float = -38f,
    val dispersionStrength: Float = 0.85f,
    val lensRefractionStrength: Float = 0.90f,
    val backLightIntensity: Float = 0.44f,
    val innerGlowAlpha: Float = 0.08f
) {
    companion object {
        /** Floating glassmorphic Now Playing dock over scrolling screens */
        val Dock = LiquidGlassSpec(
            baseFillTop = Color(0xA8121216),
            baseFillBottom = Color(0xC8050508),
            lensTintTop = Color(0x6E101016),
            lensTintBottom = Color(0x8C050508),
            bezelThicknessFraction = 0.28f,
            fresnelIntensity = 0.56f,
            fresnelPower = 2.2f,
            glareIntensity = 0.50f,
            glareAngleDeg = -34f,
            dispersionStrength = 0.95f,
            lensRefractionStrength = 1.0f,
            backLightIntensity = 0.48f,
            innerGlowAlpha = 0.09f
        )

        /** Ambient-backdrop translucent variant (Radio Cover Flow dark mesh) */
        val AmbientDock = LiquidGlassSpec(
            baseFillTop = Color(0x6616161C),
            baseFillBottom = Color(0x8A08080B),
            lensTintTop = Color(0x52121218),
            lensTintBottom = Color(0x7006060A),
            bezelThicknessFraction = 0.30f,
            fresnelIntensity = 0.62f,
            fresnelPower = 2.0f,
            glareIntensity = 0.54f,
            glareAngleDeg = -34f,
            dispersionStrength = 1.0f,
            lensRefractionStrength = 1.08f,
            backLightIntensity = 0.50f,
            innerGlowAlpha = 0.10f
        )

        /** Primary CTA button: smoked black obsidian glass with prominent RGB burst on touch/select */
        val PrimaryButton = LiquidGlassSpec(
            baseFillTop = Color(0xDE18181E),
            baseFillBottom = Color(0xF0070709),
            lensTintTop = Color(0x7814141B),
            lensTintBottom = Color(0x9606060A),
            bezelThicknessFraction = 0.30f,
            fresnelIntensity = 0.60f,
            fresnelPower = 2.1f,
            glareIntensity = 0.50f,
            glareAngleDeg = -36f,
            dispersionStrength = 1.0f,
            lensRefractionStrength = 0.96f,
            backLightIntensity = 0.46f,
            innerGlowAlpha = 0.10f
        )

        /** Secondary button: calm smoked glass when resting, vivid RGB prism on touch */
        val SecondaryButton = LiquidGlassSpec(
            baseFillTop = Color(0xD4101014),
            baseFillBottom = Color(0xEA040406),
            lensTintTop = Color(0x6B0F0F14),
            lensTintBottom = Color(0x88040407),
            bezelThicknessFraction = 0.24f,
            fresnelIntensity = 0.38f,
            fresnelPower = 2.6f,
            glareIntensity = 0.32f,
            glareAngleDeg = -36f,
            dispersionStrength = 0.92f,
            lensRefractionStrength = 0.88f,
            backLightIntensity = 0.40f,
            innerGlowAlpha = 0.05f
        )

        /** Filter / selection chip (calm still glass when unselected; vivid RGB glass when selected) */
        val ChipUnselected = LiquidGlassSpec(
            baseFillTop = Color(0xC60D0D11),
            baseFillBottom = Color(0xE0040406),
            lensTintTop = Color(0x640D0D12),
            lensTintBottom = Color(0x80040407),
            bezelThicknessFraction = 0.22f,
            fresnelIntensity = 0.30f,
            fresnelPower = 2.8f,
            glareIntensity = 0.24f,
            glareAngleDeg = -38f,
            dispersionStrength = 0.90f,
            lensRefractionStrength = 0.85f,
            backLightIntensity = 0.36f,
            innerGlowAlpha = 0.04f
        )

        val ChipSelected = LiquidGlassSpec(
            baseFillTop = Color(0xE6202028),
            baseFillBottom = Color(0xF20A0A0E),
            lensTintTop = Color(0x7C1A1A24),
            lensTintBottom = Color(0x9A08080D),
            bezelThicknessFraction = 0.32f,
            fresnelIntensity = 0.72f,
            fresnelPower = 1.9f,
            glareIntensity = 0.62f,
            glareAngleDeg = -35f,
            dispersionStrength = 1.15f,
            lensRefractionStrength = 1.02f,
            backLightIntensity = 0.52f,
            innerGlowAlpha = 0.14f
        )
    }
}

/**
 * Applies `iyinchao/liquid-glass-studio` optical Liquid Glass optics:
 * - **Resting buttons (`!isSelected && !isPressed`):** calm smoked obsidian glass with static
 *   monochrome Fresnel edge and **zero moving lights**.
 * - **Selected or touched buttons (`isSelected || isPressed`):** prominent 3-channel **RGB**
 *   chromatic aberration along curved bevels plus reactive behind-glass illumination.
 * - **Real lens distortion:** whenever a [LiquidGlassBackdropHost] supplies live app content behind
 *   the button, refracts underlying elements through a curved convex lens shader on Android 13+,
 *   hardware convex lens magnification on Android 12, and crash-safe curved translucent glass on
 *   Android 7–11 (including Android 10 / API 29).
 */
fun Modifier.liquidGlassSurface(
    spec: LiquidGlassSpec = LiquidGlassSpec.PrimaryButton,
    cornerRadius: Dp = 999.dp,
    isPressed: Boolean = false,
    isSelected: Boolean = false,
    enableLensDistortion: Boolean = true,
    elevation: Dp = 8.dp
): Modifier = composed {
    val tokens = LocalSonoraTokens.current
    val shape: Shape = remember(cornerRadius) {
        if (cornerRadius >= 500.dp) CircleShape else RoundedCornerShape(cornerRadius)
    }

    // Simple Palette mode: crisp flat Material 3 surface without glass blur, refraction, or RGB halos
    if (!tokens.glassmorphismEnabled) {
        val simpleFill = when {
            isSelected -> MaterialTheme.colorScheme.primaryContainer
            spec === LiquidGlassSpec.PrimaryButton -> MaterialTheme.colorScheme.primary
            spec === LiquidGlassSpec.Dock || spec === LiquidGlassSpec.AmbientDock -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        }
        val simpleBorder = when {
            isSelected || isPressed -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
            spec === LiquidGlassSpec.PrimaryButton -> Color.Transparent
            else -> MaterialTheme.colorScheme.outlineVariant
        }
        return@composed this
            .clip(shape)
            .background(simpleFill, shape)
            .then(
                if (simpleBorder.alpha > 0.01f) {
                    Modifier.border(width = 1.dp, color = simpleBorder, shape = shape)
                } else {
                    Modifier
                }
            )
    }

    val lightState = LocalLiquidGlassLight.current
    val backdrop = if (enableLensDistortion) LocalLiquidGlassBackdrop.current else null
    val touchHolder = remember { TouchHitHolder() }

    // Brief release hold on tap so quick taps visibly bloom at the hit spot and smoothly fade out
    var touchFlashActive by remember { mutableStateOf(false) }
    val effectivePressed = isPressed || touchHolder.isPointerDown.value
    LaunchedEffect(effectivePressed) {
        if (effectivePressed) {
            touchFlashActive = true
        } else if (touchFlashActive) {
            delay(210L)
            touchFlashActive = false
        }
    }

    val pressBoost by animateFloatAsState(
        targetValue = if (effectivePressed || touchFlashActive) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = if (effectivePressed) Spring.StiffnessHigh else Spring.StiffnessMediumLow
        ),
        label = "liquid_glass_press_boost"
    )
    val selectBoost by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "liquid_glass_select_boost"
    )
    val activeFocus = maxOf(pressBoost, selectBoost)

    // Isolated API 33+ AGSL handles — NEVER loads RuntimeShader or RenderEffect on API 24–32
    val bevelShaderHandle: LiquidGlassBevelShaderHandle? = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { LiquidGlassApi33.createBevelShaderHandle() }.getOrNull()
        } else {
            null
        }
    }
    val lensShaderHandle: LiquidGlassLensShaderHandle? = remember(enableLensDistortion) {
        if (enableLensDistortion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { LiquidGlassApi33.createLensShaderHandle() }.getOrNull()
        } else {
            null
        }
    }
    // Only allocate a dedicated lens GraphicsLayer on API 33+ where AGSL RenderEffect is applied
    val lensLayer = if (lensShaderHandle != null) rememberGraphicsLayer() else null

    val positionHolder = remember { PositionHolder() }

    this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val activeChange = event.changes.firstOrNull { it.pressed }
                    if (activeChange != null) {
                        val pos = activeChange.position
                        if (pos.x.isFinite() && pos.y.isFinite()) {
                            touchHolder.hitXState.floatValue = pos.x
                            touchHolder.hitYState.floatValue = pos.y
                            touchHolder.hasHitState.value = true
                        }
                        if (!touchHolder.isPointerDown.value) {
                            touchHolder.isPointerDown.value = true
                        }
                    } else if (touchHolder.isPointerDown.value) {
                        touchHolder.isPointerDown.value = false
                    }
                }
            }
        }
        .onGloballyPositioned { coords ->
            positionHolder.rootTopLeft = coords.positionInRoot()
            positionHolder.hasPosition = true
        }
        // Behind-glass reactive glow localized around the touch hit area (or subtle rim on selected chips)
        .drawBehind {
            if (activeFocus <= 0.01f || size.width <= 1f || size.height <= 1f ||
                !size.width.isFinite() || !size.height.isFinite()
            ) {
                return@drawBehind
            }

            val lx = lightState.lightXState.floatValue
            val ly = lightState.lightYState.floatValue
            val motion = lightState.motionEnergyState.floatValue
            val hasTouch = touchHolder.hasHitState.value
            val hitX = if (hasTouch) touchHolder.hitXState.floatValue.coerceIn(0f, size.width) else size.width * 0.5f
            val hitY = if (hasTouch) touchHolder.hitYState.floatValue.coerceIn(0f, size.height) else size.height * 0.5f

            val useLocalizedHit = pressBoost > 0.02f && hasTouch
            val centerX = if (useLocalizedHit) hitX else size.width * (0.5f + lx * 0.30f)
            val centerY = if (useLocalizedHit) hitY else size.height * (0.5f + ly * 0.26f)
            val haloRadius = if (useLocalizedHit) {
                (size.minDimension * 0.78f).coerceAtLeast(24f)
            } else {
                (size.maxDimension * 0.48f).coerceAtLeast(size.minDimension * 0.95f).coerceAtLeast(16f)
            }
            val backStrength = (
                spec.backLightIntensity * (
                    selectBoost * (0.34f + motion * 0.45f) +
                        pressBoost * 0.52f
                    )
                ).coerceIn(0f, 0.65f)

            if (backStrength > 0.01f && haloRadius > 1f) {
                val splitPx = (2.8.dp.toPx() + 3.2.dp.toPx() * pressBoost) * spec.dispersionStrength

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFF244C).copy(alpha = backStrength * 0.36f),
                            Color.Transparent
                        ),
                        center = Offset(centerX + splitPx, centerY - splitPx * 0.4f),
                        radius = haloRadius * 0.82f
                    ),
                    radius = haloRadius * 0.82f,
                    center = Offset(centerX + splitPx, centerY - splitPx * 0.4f)
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF28A4FF).copy(alpha = backStrength * 0.38f),
                            Color.Transparent
                        ),
                        center = Offset(centerX - splitPx, centerY + splitPx * 0.3f),
                        radius = haloRadius * 0.82f
                    ),
                    radius = haloRadius * 0.82f,
                    center = Offset(centerX - splitPx, centerY + splitPx * 0.3f)
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = backStrength * 0.30f),
                            Color.Transparent
                        ),
                        center = Offset(centerX, centerY),
                        radius = haloRadius * 0.76f
                    ),
                    radius = haloRadius * 0.76f,
                    center = Offset(centerX, centerY)
                )
            }
        }
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.65f),
            spotColor = Color.Black.copy(alpha = 0.65f)
        )
        .clip(shape)
        .drawWithContent {
            if (size.width <= 1f || size.height <= 1f || !size.width.isFinite() || !size.height.isFinite()) {
                drawContent()
                return@drawWithContent
            }
            val radiusPx = if (cornerRadius >= 500.dp) {
                size.minDimension / 2f
            } else {
                cornerRadius.toPx().coerceAtMost(size.minDimension / 2f)
            }

            // 1. Live optical lens distortion of app elements behind this glass button (API 31+)
            val backdropLayer = backdrop?.graphicsLayer
            val canRefractBackdrop = enableLensDistortion &&
                backdrop != null &&
                backdropLayer != null &&
                backdrop.isRecorded &&
                !backdrop.isRecordingNow &&
                positionHolder.hasPosition &&
                backdrop.hostSize.width > 0 &&
                backdrop.hostSize.height > 0 &&
                size.width >= 4f &&
                size.height >= 4f

            var renderedLensBackdrop = false
            if (canRefractBackdrop && backdrop != null && backdropLayer != null) {
                val relX = positionHolder.rootTopLeft.x - backdrop.hostRootTopLeft.x
                val relY = positionHolder.rootTopLeft.y - backdrop.hostRootTopLeft.y
                val wPx = size.width.roundToInt().coerceAtLeast(1)
                val hPx = size.height.roundToInt().coerceAtLeast(1)
                val withinHost = relX.isFinite() &&
                    relY.isFinite() &&
                    relX + size.width > 0f &&
                    relY + size.height > 0f &&
                    relX < backdrop.hostSize.width.toFloat() &&
                    relY < backdrop.hostSize.height.toFloat()

                if (withinHost) {
                    runCatching {
                        if (lensShaderHandle != null && lensLayer != null) {
                            lensLayer.renderEffect = lensShaderHandle.buildRenderEffect(
                                width = size.width,
                                height = size.height,
                                cornerRadiusPx = radiusPx,
                                refractionStrength = spec.lensRefractionStrength,
                                chromaticSplit = spec.dispersionStrength,
                                activeFocus = activeFocus
                            )
                            lensLayer.record(size = IntSize(wPx, hPx)) {
                                translate(left = -relX, top = -relY) {
                                    drawLayer(backdropLayer)
                                }
                            }
                            drawLayer(lensLayer)
                        } else {
                            // API 31–32 hardware convex lens magnification
                            val lensScale = 1.075f + 0.035f * activeFocus
                            scale(
                                scaleX = lensScale,
                                scaleY = lensScale,
                                pivot = Offset(size.width * 0.5f, size.height * 0.5f)
                            ) {
                                translate(left = -relX, top = -relY) {
                                    drawLayer(backdropLayer)
                                }
                            }
                        }
                        renderedLensBackdrop = true
                    }
                }
            }

            // 2. Obsidian smoked glass fill (semi-translucent over BackdropHost so scrolling elements show through)
            val useTranslucentLensTint = renderedLensBackdrop || (backdrop?.isTranslucentHostPresent == true)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = if (useTranslucentLensTint) {
                        listOf(spec.lensTintTop, spec.lensTintBottom)
                    } else {
                        listOf(spec.baseFillTop, spec.baseFillBottom)
                    }
                ),
                cornerRadius = CornerRadius(radiusPx, radiusPx)
            )

            val lx = if (selectBoost > 0.01f) lightState.lightXState.floatValue else 0f
            val ly = if (selectBoost > 0.01f) lightState.lightYState.floatValue else 0f
            val motion = if (selectBoost > 0.01f) lightState.motionEnergyState.floatValue else 0f
            val dynamicAngleDeg = if (selectBoost > 0.01f) {
                spec.glareAngleDeg + lightState.glareAngleOffsetDegState.floatValue * selectBoost
            } else {
                spec.glareAngleDeg
            }

            val hasTouch = touchHolder.hasHitState.value
            val hitX = if (hasTouch) touchHolder.hitXState.floatValue.coerceIn(0f, size.width) else size.width * 0.5f
            val hitY = if (hasTouch) touchHolder.hitYState.floatValue.coerceIn(0f, size.height) else size.height * 0.5f
            val hitCenter = Offset(hitX, hitY)
            val hitRadius = maxOf(size.minDimension * 0.92f, size.maxDimension * 0.44f, 28f)

            // Localized hit-area interior light bloom (bright at finger press point, fades smoothly across the rest of the button)
            if (pressBoost > 0.008f) {
                drawRoundRect(
                    brush = Brush.radialGradient(
                        0.0f to Color.White.copy(alpha = (0.34f * pressBoost).coerceAtMost(0.42f)),
                        0.34f to Color.White.copy(alpha = (0.15f * pressBoost).coerceAtMost(0.22f)),
                        0.68f to Color.White.copy(alpha = (0.04f * pressBoost).coerceAtMost(0.08f)),
                        1.0f to Color.Transparent,
                        center = hitCenter,
                        radius = hitRadius
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
            } else if (selectBoost > 0.01f && spec.innerGlowAlpha > 0f) {
                val glowCenter = Offset(
                    x = size.width * (0.5f + lx * 0.36f),
                    y = size.height * (0.5f + ly * 0.30f)
                )
                val innerAlpha = spec.innerGlowAlpha * selectBoost * (1.0f + 0.45f * motion)
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = innerAlpha.coerceAtMost(0.24f)),
                            Color.Transparent
                        ),
                        center = glowCenter,
                        radius = (size.maxDimension * 0.58f).coerceAtLeast(1f)
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
            }

            // 3. Button content (crisp white label/icon)
            drawContent()

            // 4. Optical glass bevel + localized hit-area specular & chromatic edge highlight
            var drewAgslBevel = false
            if (bevelShaderHandle != null) {
                drewAgslBevel = runCatching {
                    val bezelPx = (size.minDimension * spec.bezelThicknessFraction).coerceIn(6f, 36f)
                    val glareRad = Math.toRadians(dynamicAngleDeg.toDouble()).toFloat()
                    val brush = bevelShaderHandle.buildBrush(
                        width = size.width,
                        height = size.height,
                        cornerRadiusPx = radiusPx,
                        bezelPx = bezelPx,
                        fresnelIntensity = spec.fresnelIntensity,
                        fresnelPower = spec.fresnelPower,
                        glareIntensity = spec.glareIntensity,
                        glareAngleRad = glareRad,
                        dispersionStrength = spec.dispersionStrength,
                        pressBoost = pressBoost,
                        selectBoost = selectBoost,
                        lightX = lx,
                        lightY = ly,
                        motionEnergy = motion,
                        touchX = hitX,
                        touchY = hitY,
                        hasTouch = if (hasTouch) 1f else 0f
                    )
                    drawRoundRect(
                        brush = brush,
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                    true
                }.getOrDefault(false)
            }

            if (!drewAgslBevel) {
                // Precision Android 7–12 fallback (including Android 10):
                // Calm static monochrome meniscus rim when resting; hit-localized radial specular + chromatic edge on press!
                val rad = Math.toRadians(dynamicAngleDeg.toDouble())
                val dirX = cos(rad).toFloat()
                val dirY = sin(rad).toFloat()
                val start = Offset(
                    x = size.width * (0.5f - dirX * 0.5f),
                    y = size.height * (0.5f - dirY * 0.5f)
                )
                val end = Offset(
                    x = size.width * (0.5f + dirX * 0.5f),
                    y = size.height * (0.5f + dirY * 0.5f)
                )

                // Calm top curved specular lens dome (never blasts entire button on press)
                val domeHeight = (size.height * 0.44f).coerceAtLeast(1f)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (0.12f + 0.05f * selectBoost) * spec.glareIntensity),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = domeHeight
                    ),
                    topLeft = Offset(1.dp.toPx(), 0.5.dp.toPx()),
                    size = Size((size.width - 2.dp.toPx()).coerceAtLeast(0f), domeHeight),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )

                // Touch-localized edge light + RGB chromatic edge dispersion fading out from the hit area!
                if (pressBoost > 0.01f) {
                    val rimRadius = maxOf(size.minDimension * 1.05f, size.maxDimension * 0.48f, 32f)
                    val caShiftPx = (1.5.dp.toPx() * spec.dispersionStrength).coerceAtMost(3f)

                    if (spec.dispersionStrength > 0.05f) {
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                0.0f to Color(0xFFFF2A55).copy(alpha = (0.62f * pressBoost).coerceAtMost(0.75f)),
                                0.55f to Color(0xFFFF4D6D).copy(alpha = (0.24f * pressBoost).coerceAtMost(0.32f)),
                                1.0f to Color.Transparent,
                                center = Offset(hitX + caShiftPx, hitY - caShiftPx * 0.4f),
                                radius = rimRadius
                            ),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(width = 1.9.dp.toPx())
                        )
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                0.0f to Color(0xFF28A4FF).copy(alpha = (0.64f * pressBoost).coerceAtMost(0.78f)),
                                0.55f to Color(0xFF56CCF2).copy(alpha = (0.24f * pressBoost).coerceAtMost(0.32f)),
                                1.0f to Color.Transparent,
                                center = Offset(hitX - caShiftPx, hitY + caShiftPx * 0.4f),
                                radius = rimRadius
                            ),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = Stroke(width = 1.9.dp.toPx())
                        )
                    }

                    // Bright white specular rim right at the finger hit point, fading to transparent on the far side
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            0.0f to Color.White.copy(alpha = (0.86f * pressBoost).coerceAtMost(0.92f)),
                            0.45f to Color.White.copy(alpha = (0.36f * pressBoost).coerceAtMost(0.45f)),
                            1.0f to Color.Transparent,
                            center = hitCenter,
                            radius = rimRadius
                        ),
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                } else if (selectBoost > 0.01f && spec.dispersionStrength > 0.05f) {
                    val caOffsetPx = (1.4.dp.toPx() + 0.6.dp.toPx() * motion) * spec.dispersionStrength
                    val caAlpha = 0.62f * selectBoost * spec.dispersionStrength.coerceAtMost(1.05f)
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFFF244C).copy(alpha = caAlpha.coerceAtMost(0.85f)),
                                Color.Transparent,
                                Color(0xFFFF5A36).copy(alpha = (caAlpha * 0.58f).coerceAtMost(0.75f))
                            ),
                            start = start,
                            end = end
                        ),
                        topLeft = Offset(caOffsetPx * dirX, caOffsetPx * dirY),
                        size = size,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF28A4FF).copy(alpha = (caAlpha * 0.65f).coerceAtMost(0.82f)),
                                Color.Transparent,
                                Color(0xFF6366F1).copy(alpha = caAlpha.coerceAtMost(0.85f))
                            ),
                            start = end,
                            end = start
                        ),
                        topLeft = Offset(-caOffsetPx * dirX, -caOffsetPx * dirY),
                        size = size,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                }

                // Calm resting monochrome white Fresnel rim
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (0.44f + 0.20f * selectBoost) * spec.fresnelIntensity.coerceAtLeast(0.55f)),
                            Color.White.copy(alpha = 0.12f),
                            Color.White.copy(alpha = (0.24f + 0.14f * selectBoost) * spec.glareIntensity.coerceAtLeast(0.4f))
                        ),
                        start = start,
                        end = end
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = 1.1.dp.toPx())
                )
            }
        }
}

private class TouchHitHolder {
    val hitXState = mutableFloatStateOf(0f)
    val hitYState = mutableFloatStateOf(0f)
    val hasHitState = mutableStateOf(false)
    val isPointerDown = mutableStateOf(false)
}

private class PositionHolder {
    @Volatile
    var rootTopLeft: Offset = Offset.Zero

    @Volatile
    var hasPosition: Boolean = false
}

/**
 * Primary action button styled with Liquid Glass Studio obsidian glass, lens distortion over
 * underlying app content, calm resting finish (no moving lights), and prominent RGB chromatic
 * aberration when touched or selected.
 */
@Composable
fun LiquidGlassPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    cornerRadius: Dp = 999.dp,
    hapticKind: MixaHapticKind = MixaHapticKind.CONFIRM,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    LiquidGlassActionButton(
        onClick = onClick,
        spec = LiquidGlassSpec.PrimaryButton,
        modifier = modifier,
        enabled = enabled,
        selected = selected,
        cornerRadius = cornerRadius,
        hapticKind = hapticKind,
        contentPadding = contentPadding,
        content = content
    )
}

/**
 * Secondary action button styled with smoked black Liquid Glass optics and crisp white content.
 */
@Composable
fun LiquidGlassSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    cornerRadius: Dp = 999.dp,
    hapticKind: MixaHapticKind = MixaHapticKind.TAP,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit
) {
    LiquidGlassActionButton(
        onClick = onClick,
        spec = LiquidGlassSpec.SecondaryButton,
        modifier = modifier,
        enabled = enabled,
        selected = selected,
        cornerRadius = cornerRadius,
        hapticKind = hapticKind,
        contentPadding = contentPadding,
        content = content
    )
}

/**
 * Compact circular/squircle Liquid Glass icon button (48dp touch target) for minimalist headers.
 */
@Composable
fun LiquidGlassIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    spec: LiquidGlassSpec = LiquidGlassSpec.SecondaryButton,
    size: Dp = 44.dp,
    cornerRadius: Dp = 999.dp,
    hapticKind: MixaHapticKind = MixaHapticKind.TAP,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    val tokens = LocalSonoraTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "liquid_glass_icon_scale"
    )
    val contentBaseColor = when {
        tokens.glassmorphismEnabled -> Color.White
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        spec === LiquidGlassSpec.PrimaryButton -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.50f
            }
            .liquidGlassSurface(
                spec = spec,
                cornerRadius = cornerRadius,
                isPressed = isPressed && enabled,
                isSelected = selected && enabled,
                elevation = if (isPressed) 4.dp else 8.dp
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = if (tokens.glassmorphismEnabled) null else ripple(color = contentBaseColor)
            ) {
                MixaHaptics.perform(view, hapticKind)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentBaseColor.copy(alpha = if (enabled) 1f else 0.45f)) {
            content()
        }
    }
}

/**
 * Monochrome Liquid Glass filter chip:
 * - Unselected: calm smoked glass with zero moving lights.
 * - Selected or touched: prominent RGB chromatic aberration bevel + reactive light.
 */
@Composable
fun LiquidGlassFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit
) {
    LiquidGlassActionButton(
        onClick = onClick,
        spec = if (selected) LiquidGlassSpec.ChipSelected else LiquidGlassSpec.ChipUnselected,
        modifier = modifier,
        enabled = enabled,
        selected = selected,
        cornerRadius = 999.dp,
        hapticKind = MixaHapticKind.TAP,
        contentPadding = contentPadding,
        contentAlpha = if (!enabled) 0.36f else if (selected) 1f else 0.72f,
        minHeight = 36.dp,
        content = content
    )
}

@Composable
private fun LiquidGlassActionButton(
    onClick: () -> Unit,
    spec: LiquidGlassSpec,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    cornerRadius: Dp = 999.dp,
    hapticKind: MixaHapticKind = MixaHapticKind.TAP,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
    contentAlpha: Float = if (enabled) 1f else 0.38f,
    minHeight: Dp = 44.dp,
    content: @Composable RowScope.() -> Unit
) {
    val view = LocalView.current
    val tokens = LocalSonoraTokens.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "liquid_glass_button_scale"
    )
    val contentBaseColor = when {
        tokens.glassmorphismEnabled -> Color.White
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        spec === LiquidGlassSpec.PrimaryButton -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .defaultMinSize(minHeight = minHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.55f
            }
            .liquidGlassSurface(
                spec = spec,
                cornerRadius = cornerRadius,
                isPressed = isPressed && enabled,
                isSelected = selected && enabled,
                elevation = if (isPressed) 4.dp else 8.dp
            )
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = if (tokens.glassmorphismEnabled) null else ripple(color = contentBaseColor)
            ) {
                MixaHaptics.perform(view, hapticKind)
                onClick()
            }
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides contentBaseColor.copy(alpha = contentAlpha)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                content = content
            )
        }
    }
}
