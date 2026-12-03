package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.data.local.UserAudioSettings
import com.example.domain.model.PlayerBackdropStyle
import com.example.domain.model.ThemeAccent
import com.example.domain.model.ThemeCornerStyle
import com.example.domain.model.ThemeMode
import com.example.experimental.MixaBuildChannel
import com.example.experimental.MixaLabRegistry
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.MixaHapticKind
import com.example.ui.theme.hapticClickable

@Composable
fun AppCustomizationSettingsCard(
    userSettings: UserAudioSettings,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectThemeAccent: (ThemeAccent) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectCornerStyle: (ThemeCornerStyle) -> Unit,
    onSelectBackdropStyle: (PlayerBackdropStyle) -> Unit,
    onToggleGlassmorphism: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tokens = LocalSonoraTokens.current
    val view = LocalView.current
    val primary = MaterialTheme.colorScheme.primary
    var expanded by remember { mutableStateOf(false) }
    var headerDragY by remember { mutableFloatStateOf(0f) }

    Surface(
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(tokens.chipCornerRadius))
                    .pointerInput(expanded) {
                        detectVerticalDragGestures(
                            onDragStart = { headerDragY = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                headerDragY += dragAmount
                                if (headerDragY > 36f && !expanded) {
                                    expanded = true
                                    headerDragY = 0f
                                } else if (headerDragY < -36f && expanded) {
                                    expanded = false
                                    headerDragY = 0f
                                }
                            },
                            onDragEnd = { headerDragY = 0f },
                            onDragCancel = { headerDragY = 0f }
                        )
                    }
                    .hapticClickable(kind = MixaHapticKind.TAP) { expanded = !expanded }
                    .testTag("settings_customization_header"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "App Customization",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${userSettings.themeMode.label} • ${if (userSettings.glassmorphismEnabled) "Glassmorphism" else "Simple Palette"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse customization" else "Expand customization",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Quick-access Glassmorphism vs Simple Palette switch always visible
            Surface(
                shape = RoundedCornerShape(tokens.chipCornerRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = if (userSettings.glassmorphismEnabled) "Glassmorphism Mode" else "Simple Palette Mode",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (userSettings.glassmorphismEnabled) {
                                "Turn off for a clean flat simple palette"
                            } else {
                                "Flat solid surfaces active — turn on for glass"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = userSettings.glassmorphismEnabled,
                        onCheckedChange = { enabled ->
                            com.example.ui.theme.MixaHaptics.toggle(view, enabled)
                            onToggleGlassmorphism(enabled)
                        },
                        modifier = Modifier.testTag("settings_glassmorphism_switch")
                    )
                }
            }

            ThemePreviewCard(settings = userSettings)

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
            ) {
                ThemeCustomizationControls(
                    settings = userSettings,
                    onSelectThemeMode = onSelectThemeMode,
                    onSelectAccent = onSelectThemeAccent,
                    onToggleDynamicColor = onToggleDynamicColor,
                    onSelectCornerStyle = onSelectCornerStyle,
                    onSelectBackdropStyle = onSelectBackdropStyle,
                    onToggleGlassmorphism = onToggleGlassmorphism
                )
            }
        }
    }
}

@Composable
fun ExperimentalLabSettingsCard(
    modifier: Modifier = Modifier
) {
    if (!MixaBuildChannel.isExperimental) return
    val tokens = LocalSonoraTokens.current
    val context = LocalContext.current
    val primary = MaterialTheme.colorScheme.primary
    val enabledMap by MixaLabRegistry.enabledMap.collectAsStateWithLifecycle()
    val experiments = MixaLabRegistry.experiments

    Surface(
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_experimental_lab_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = null,
                        tint = WaveformTealPlayed
                    )
                    Column {
                        Text(
                            text = "Mixa Lab",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Side-by-side experimental build",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                PipelineTagPill(text = "SANDBOX", accent = WaveformTealPlayed)
            }

            Surface(
                shape = RoundedCornerShape(tokens.chipCornerRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ISOLATED PACKAGE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = WaveformTealPlayed
                    )
                    Text(
                        text = MixaBuildChannel.packageId,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Runs alongside original Mixa with separate playlists, settings, and extensions. Validated features migrate cleanly into core Mixa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (experiments.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(tokens.chipCornerRadius),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lab Baseline Ready",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Synced with Mixa v2.5. New experimental feature toggles will appear here as we build them.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                experiments.forEach { spec ->
                    val checked = enabledMap[spec.id] ?: spec.defaultEnabled
                    Surface(
                        shape = RoundedCornerShape(tokens.chipCornerRadius),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = spec.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    PipelineTagPill(text = spec.status.label, accent = primary)
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = spec.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = checked,
                                onCheckedChange = { enabled ->
                                    MixaLabRegistry.setEnabled(context, spec.id, enabled)
                                },
                                modifier = Modifier.testTag("lab_experiment_toggle_${spec.id}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AboutAppSettingsCard(
    modifier: Modifier = Modifier
) {
    val tokens = LocalSonoraTokens.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val isExperimental = MixaBuildChannel.isExperimental

    Surface(
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_about_app_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isExperimental) "About Mixa Lab" else "About Mixa",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isExperimental) {
                        PipelineTagPill(text = "LAB", accent = WaveformTealPlayed)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = primary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Mixa Brand Logo Banner
            Surface(
                shape = RoundedCornerShape(tokens.heroCornerRadius),
                color = Color(0xFF0A0A0C),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("about_mixa_logo_banner")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    primary.copy(alpha = 0.22f),
                                    tertiary.copy(alpha = 0.14f),
                                    Color.Transparent
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(tokens.cardCornerRadius),
                            color = Color.Black,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_mixa_splash_logo),
                                contentDescription = "Mixa App Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isExperimental) "Mixa Lab" else "Mixa",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = if (isExperimental) {
                                    "Experimental Sandbox • Side-by-Side Build"
                                } else {
                                    "Unified Hi-Res Streaming & Hybrid Audio Engine"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.80f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PipelineTagPill(text = "32-bit Float PCM", accent = WaveformTealPlayed)
                                PipelineTagPill(text = "Gapless + Crossfade", accent = secondary)
                            }
                        }
                    }
                }
            }

            // What's New / Recent Additions
            Surface(
                shape = RoundedCornerShape(tokens.chipCornerRadius),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("about_whats_new_section")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "WHAT'S NEW IN v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = primary
                        )
                        PipelineTagPill(text = "Latest", accent = primary)
                    }
                    PipelineDetailRow(
                        icon = Icons.Rounded.AutoAwesome,
                        tint = Color.White,
                        title = "Optical Lens Distortion & Focused RGB Glass",
                        description = "Real-time AGSL convex meniscus lens refraction bends app content scrolling behind floating glass buttons & docks, with prominent 3-channel RGB chromatic aberration exclusively on selected or touched controls and zero moving lights on resting buttons."
                    )
                    PipelineDetailRow(
                        icon = Icons.Rounded.GraphicEq,
                        tint = Color.White,
                        title = "Subtle Music-Reactive Background Lights",
                        description = "Zero-permission bit-perfect ExoPlayer PCM audio tap analyzes real-time bass, treble, and beat transients so subtle studio lights in the black background, Radio mesh, and Now Playing backdrop gently breathe with playing music."
                    )
                    PipelineDetailRow(
                        icon = Icons.Rounded.Bolt,
                        tint = Color.White,
                        title = "High-Resolution Album Art Engine",
                        description = "Upgrades YouTube Music, Apple, Deezer, Qobuz, Tidal & extension art to 1000–1280px with 404 fallback, extracts embedded FLAC/MP3 covers, fetches 1200px HD art, and decodes 32-bit ARGB_8888 up to 1440px."
                    )
                    PipelineDetailRow(
                        icon = Icons.Rounded.Radio,
                        tint = Color.White,
                        title = "Minimalist Library, Collapsible Radio & Mornye 5.5",
                        description = "Streamlined Library header, pill-free inline technical specs, collapsible Cover Flow Radio with persistent bottom dock, and isolated Mornye 5.5.0 QuickJS sandbox."
                    )
                }
            }

            // Streaming Tech Pipeline
            Surface(
                shape = RoundedCornerShape(tokens.chipCornerRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "MUSIC STREAMING PIPELINE",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = primary
                    )
                    PipelineDetailRow(
                        icon = Icons.Rounded.Hub,
                        tint = primary,
                        title = "Dual Discovery & ISRC Router",
                        description = "Native YouTube InnerTube clients (ANDROID_VR, WEB_REMIX, IOS + SAPISIDHASH account auth) run alongside QuickJS-sandboxed Mornye .sflx extensions with automatic ISRC cross-matching."
                    )
                    PipelineDetailRow(
                        icon = Icons.Rounded.Security,
                        tint = tokens.emeraldAccent,
                        title = "Resilient Resolution & Decryption",
                        description = "NewPipeExtractor signature recovery feeds Media3 ExoPlayer via a 512 KB chunked failover ResolvingDataSource, HLS fallback, and on-the-fly Blowfish stream decryption."
                    )
                    PipelineDetailRow(
                        icon = Icons.Rounded.GraphicEq,
                        tint = secondary,
                        title = "Audio Sink, Dual-Deck Transitions & DSP",
                        description = "DefaultAudioSink preserves 32-bit float PCM (with optional EQ bypass for lossless), paired with a 5-band hardware EQ and dual-deck setPauseAtEndOfMediaItems gapless/crossfade engine."
                    )
                    PipelineDetailRow(
                        icon = Icons.Rounded.Lyrics,
                        tint = tertiary,
                        title = "Time-Synced .LRC Engine",
                        description = "Multi-timestamp .lrc parser resolves sidecar files, LRCLIB synced catalogs, and manual SAF imports with millimeter-accurate position tracking."
                    )
                }
            }

            // Hybrid Playlists Tech Pipeline
            Surface(
                shape = RoundedCornerShape(tokens.chipCornerRadius),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "HYBRID PLAYLISTS PIPELINE",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = tokens.emeraldAccent
                    )
                    PipelineDetailRow(
                        icon = Icons.Rounded.Storage,
                        tint = tokens.emeraldAccent,
                        title = "Relational Room Graph",
                        description = "Playlists and tracks persist offline in Room SQLite using ordered PlaylistTrackCrossRef joins, preserving exact track order, source metadata, and stream quality variants."
                    )
                    PipelineDetailRow(
                        icon = Icons.AutoMirrored.Rounded.QueueMusic,
                        tint = primary,
                        title = "Cross-Source Unified Queue",
                        description = "Mix local MediaStore/SAF FLAC & MP3 files, YouTube Music streams, .sflx catalog tracks, and live lossless FLAC radio URLs in a single playlist resolved lazily on playback."
                    )
                }
            }
        }
    }
}

@Composable
private fun PipelineTagPill(
    text: String,
    accent: Color
) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.72f))
            .border(0.75.dp, Color.White.copy(alpha = 0.22f), shape)
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.90f)
        )
    }
}

@Composable
private fun PipelineDetailRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    description: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

