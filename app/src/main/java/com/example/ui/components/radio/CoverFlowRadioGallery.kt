package com.example.ui.components.radio

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.domain.model.Track
import com.example.ui.components.glass.LocalLiquidGlassLight
import com.example.ui.theme.MixaHaptics
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.sign

/**
 * 5-card depth-layered Apple Cover Flow overlapping carousel:
 * - Center card: largest (scale 1.0, z-index highest, sharp full brightness)
 * - Two flanking cards on each side step down cleanly (scale 0.88 and 0.76), recede in z-index,
 *   and subtly dim while fanning symmetrically behind the centerpiece.
 * - Each card renders the station's channel-name-matched Liquid Glass radio art in the top ~78%
 *   and a translucent frosted glass footer in the bottom ~22% showing Station Name & Channel Subtitle.
 */
@Composable
fun CoverFlowRadioGallery(
    stations: List<Track>,
    specs: List<RadioVisualSpec>,
    pagerState: PagerState,
    currentPlayingTrackId: String?,
    isPlaying: Boolean,
    onCenterCardTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("radio_cover_flow_gallery")
    ) {
        val cardWidth = (maxWidth * 0.50f).coerceIn(176.dp, 232.dp)
        val cardHeight = cardWidth * 1.24f
        val horizontalInset = ((maxWidth - cardWidth) / 2f).coerceAtLeast(16.dp)
        // Negative spacing pulls the ±1 and ±2 flanking cards into the signature 5-card overlap cascade
        val overlapSpacing = -(cardWidth * 0.53f)

        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = horizontalInset),
            pageSpacing = overlapSpacing,
            beyondViewportPageCount = 3,
            modifier = Modifier
                .fillMaxWidth()
                .height(cardHeight + 24.dp)
        ) { page ->
            val station = stations[page]
            val spec = specs[page]
            val isStationCurrent = currentPlayingTrackId == station.id
            val isStationLivePlaying = isStationCurrent && isPlaying

            val rawOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            val absOffset = rawOffset.absoluteValue
            val clampedAbs = absOffset.coerceIn(0f, 2.5f)
            val isCentered = absOffset < 0.35f

            // Exact 5-card stepped depth profile matching the Cover Flow mockup:
            // offset 0 -> 1.00, offset 1 -> 0.88, offset 2 -> 0.76
            val cardScale = when {
                clampedAbs <= 1f -> lerp(1.0f, 0.88f, clampedAbs)
                clampedAbs <= 2f -> lerp(0.88f, 0.76f, clampedAbs - 1f)
                else -> lerp(0.76f, 0.66f, (clampedAbs - 2f).coerceAtMost(1f))
            }

            // Subtle dimming on flanking cards (brightness ~0.75 at ±1, ~0.58 at ±2)
            val dimOverlayAlpha = when {
                clampedAbs <= 1f -> lerp(0f, 0.25f, clampedAbs)
                clampedAbs <= 2f -> lerp(0.25f, 0.44f, clampedAbs - 1f)
                else -> 0.55f
            }

            // Gentle outer tuck so the 5th cards (±2) nest neatly behind ±1 without clipping off-screen
            val outerTuckDp = if (absOffset > 1f) {
                rawOffset.sign * (absOffset - 1f).coerceAtMost(1.5f) * 20f
            } else {
                0f
            }

            val cardAlpha = if (absOffset > 2.15f) {
                (1f - (absOffset - 2.15f) * 1.8f).coerceIn(0f, 1f)
            } else {
                1f
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(cardWidth)
                    .height(cardHeight + 20.dp)
                    .zIndex(10f - clampedAbs * 2f)
                    .graphicsLayer {
                        cameraDistance = 16f * density
                        scaleX = cardScale
                        scaleY = cardScale
                        // Subtle architectural perspective cant while preserving crisp flat-front feel
                        rotationY = (rawOffset.coerceIn(-2f, 2f)) * 7.5f
                        translationX = outerTuckDp.dp.toPx()
                        alpha = cardAlpha
                    }
            ) {
                CoverFlowRadioCard(
                    station = station,
                    spec = spec,
                    isCentered = isCentered,
                    isStationCurrent = isStationCurrent,
                    isStationLivePlaying = isStationLivePlaying,
                    sheenShift = rawOffset.coerceIn(-1f, 1f),
                    dimOverlayAlpha = dimOverlayAlpha,
                    onClick = {
                        if (!isCentered) {
                            MixaHaptics.tick(view)
                            scope.launch { pagerState.animateScrollToPage(page) }
                        } else {
                            MixaHaptics.confirm(view)
                            onCenterCardTap(page)
                        }
                    },
                    modifier = Modifier
                        .width(cardWidth)
                        .height(cardHeight)
                        .testTag("radio_cover_card_${station.id}")
                )
            }
        }
    }
}

@Composable
private fun CoverFlowRadioCard(
    station: Track,
    spec: RadioVisualSpec,
    isCentered: Boolean,
    isStationCurrent: Boolean,
    isStationLivePlaying: Boolean,
    sheenShift: Float,
    dimOverlayAlpha: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cornerRadius = 18.dp
    val shape = remember { RoundedCornerShape(cornerRadius) }
    val context = LocalContext.current
    val lightState = LocalLiquidGlassLight.current

    val artworkRequest = remember(context, station.artworkUri) {
        station.artworkUri?.takeIf { it.isNotBlank() }?.let { uri ->
            ImageRequest.Builder(context)
                .data(uri)
                .size(256)
                .crossfade(true)
                .build()
        }
    }

    Box(
        modifier = modifier
            .drawBehind {
                if (isCentered) {
                    val lx = lightState.lightXState.floatValue
                    val ly = lightState.lightYState.floatValue
                    val motion = lightState.motionEnergyState.floatValue
                    val musicPresence = lightState.musicPresenceState.floatValue
                    val musicBass = lightState.musicBassState.floatValue
                    val musicBeat = lightState.musicBeatState.floatValue
                    val musicLift = musicPresence * (0.06f + musicBass * 0.14f + musicBeat * 0.10f)
                    val glowAlpha = (0.14f + motion * 0.28f + musicLift).coerceIn(0f, 0.56f)
                    val cx = size.width * (0.5f + (lx - sheenShift * 0.45f) * 0.34f)
                    val cy = size.height * (0.48f + ly * 0.30f)
                    val r = size.maxDimension * (0.68f + musicBass * 0.08f * musicPresence)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = glowAlpha),
                                spec.orbPrimary.copy(alpha = glowAlpha * 0.44f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = r
                        ),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                }
            }
            .shadow(
                elevation = if (isCentered) 24.dp else 10.dp,
                shape = shape,
                ambientColor = spec.orbPrimary.copy(alpha = 0.55f),
                spotColor = Color.Black.copy(alpha = 0.80f)
            )
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(spec.darkGlassTop, spec.darkGlassBottom),
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .drawWithContent {
                drawContent()

                // Only the centered/selected tile reads motion light; flanking tiles stay completely calm
                val lx = if (isCentered) lightState.lightXState.floatValue else 0f
                val motion = if (isCentered) lightState.motionEnergyState.floatValue else 0f
                val radiusPx = cornerRadius.toPx()

                // Flanking card depth dimming
                if (dimOverlayAlpha > 0.005f) {
                    drawRoundRect(
                        color = Color.Black.copy(alpha = dimOverlayAlpha),
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                }

                // Diagonal specular sheen (reactive only on centered card)
                val sweepX = size.width * (0.42f - sheenShift * 0.35f + lx * 0.22f)
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (isCentered) 0.11f + 0.08f * motion else 0.05f),
                            Color.Transparent
                        ),
                        start = Offset(sweepX - size.width * 0.42f, 0f),
                        end = Offset(sweepX + size.width * 0.42f, size.height * 0.58f)
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )

                // Prominent 3-channel RGB chromatic aberration rim split on the centered/selected card
                if (isCentered) {
                    val caPx = 1.65.dp.toPx() + 0.95.dp.toPx() * motion
                    val caAlpha = (0.58f + 0.28f * motion).coerceAtMost(0.90f)
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFFF244C).copy(alpha = caAlpha),
                                Color.Transparent,
                                Color(0xFFFF5A36).copy(alpha = caAlpha * 0.55f)
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        ),
                        topLeft = Offset(caPx, -caPx * 0.5f),
                        size = size,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFF22E58B).copy(alpha = caAlpha * 0.65f),
                                Color.Transparent
                            ),
                            start = Offset.Zero,
                            end = Offset(size.width, size.height)
                        ),
                        topLeft = Offset(0f, caPx * 0.55f),
                        size = size,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = 1.4.dp.toPx())
                    )
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF28A4FF).copy(alpha = caAlpha * 0.68f),
                                Color.Transparent,
                                Color(0xFF6366F1).copy(alpha = caAlpha)
                            ),
                            start = Offset(size.width, size.height),
                            end = Offset.Zero
                        ),
                        topLeft = Offset(-caPx, caPx * 0.5f),
                        size = size,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = 1.8.dp.toPx())
                    )
                }

                // Crisp semi-transparent glass border
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isCentered) 0.42f + 0.14f * motion else 0.20f),
                            spec.accentPrimary.copy(alpha = if (isStationLivePlaying) 0.42f else 0.14f),
                            Color.White.copy(alpha = if (isCentered) 0.22f else 0.10f)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = if (isStationLivePlaying) 1.3.dp.toPx() else 1.dp.toPx())
                )
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top ~78%: Square high-contrast radio archetype cover artwork
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.77f)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                spec.orbPrimary.copy(alpha = 0.52f),
                                spec.darkGlassTop.copy(alpha = 0.88f),
                                Color(0xFF0A0A0F)
                            )
                        )
                    )
            ) {
                // Subtle station artwork wash if available (blends harmoniously under the glass radio face)
                if (artworkRequest != null) {
                    AsyncImage(
                        model = artworkRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.22f,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Channel-name-matched bespoke Liquid Glass radio instrument centerpiece
                RadioFaceplateCanvas(
                    spec = spec,
                    isDark = true,
                    isLivePlaying = isStationLivePlaying,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                )

                // Top status strip: ON AIR / Archetype micro-pill + Quality badge
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CoverFlowLivePill(
                        spec = spec,
                        isOnAir = isStationLivePlaying,
                        isPausedCurrent = isStationCurrent && !isStationLivePlaying
                    )
                    Text(
                        text = spec.qualityTag,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.42f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }

                // Subtle bottom-left frequency imprint inside cover (like album cover typography)
                Text(
                    text = spec.dialFrequency,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        letterSpacing = 0.8.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.66f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            // Bottom ~23%: Translucent frosted glass footer (Artist/Station + Track/Channel)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.23f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                spec.orbPrimary.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.14f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        )
                    )
                    .drawWithContent {
                        drawContent()
                        // Subtle frosted glass top separator line
                        drawLine(
                            color = Color.White.copy(alpha = 0.18f),
                            start = Offset(0f, 0.5.dp.toPx()),
                            end = Offset(size.width, 0.5.dp.toPx()),
                            strokeWidth = 0.7.dp.toPx()
                        )
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = spec.stationBrand,
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = spec.stationSubtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp),
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CoverFlowLivePill(
    spec: RadioVisualSpec,
    isOnAir: Boolean,
    isPausedCurrent: Boolean
) {
    val pulseAlpha = if (isOnAir) {
        val transition = rememberInfiniteTransition(label = "cover_on_air")
        val value by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 800, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "cover_on_air_dot"
        )
        value
    } else {
        1f
    }

    val dotColor = if (isOnAir) Color(0xFFFF4D6D) else spec.accentPrimary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 6.dp, vertical = 2.5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.5.dp)
                .clip(CircleShape)
                .background(dotColor.copy(alpha = pulseAlpha))
        )
        Text(
            text = when {
                isOnAir -> "ON AIR"
                isPausedCurrent -> "PAUSED"
                else -> spec.kind.shortBadge
            },
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
            fontWeight = FontWeight.Bold,
            color = if (isOnAir) Color(0xFFFF93A6) else Color.White.copy(alpha = 0.86f),
            maxLines = 1
        )
    }
}
