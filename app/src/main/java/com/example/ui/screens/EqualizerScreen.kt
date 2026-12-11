package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.UserAudioSettings
import com.example.domain.model.EqPreset
import com.example.domain.model.EqualizerState
import com.example.domain.model.PlayerBackdropStyle
import com.example.domain.model.PreferredStreamQuality
import com.example.domain.model.ThemeAccent
import com.example.domain.model.ThemeCornerStyle
import com.example.domain.model.ThemeMode
import com.example.experimental.MixaBuildChannel
import com.example.ui.components.AboutAppSettingsCard
import com.example.ui.components.AppCustomizationSettingsCard
import com.example.ui.components.CrossfadeSettingsSheet
import com.example.ui.components.EqSnapHelper
import com.example.ui.components.ExperimentalLabSettingsCard
import com.example.ui.components.InteractiveEqResponseGraph
import com.example.ui.components.glass.LiquidGlassBackdropHost
import com.example.ui.components.glass.LiquidGlassFilterChip
import com.example.ui.components.glass.LiquidGlassIconButton
import com.example.ui.components.glass.LiquidGlassSecondaryButton
import com.example.ui.components.nitro.NitroCollapsibleLargeTitleHeader
import com.example.ui.theme.LocalAppBottomChromePadding
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.MixaHaptics
import com.example.ui.theme.SonoraMonoTelemetryStyle
import com.example.ui.theme.hapticClickable

@Composable
fun EqualizerScreen(
    eqState: EqualizerState,
    userSettings: UserAudioSettings,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandLevelChanged: (Int, Float) -> Unit,
    onBassBoostChanged: (Int) -> Unit,
    onToggleAutoRadio: (Boolean) -> Unit,
    onTogglePreferOpus: (Boolean) -> Unit,
    onToggleAutoSkipBroken: (Boolean) -> Unit = {},
    onSelectPreferredStreamQuality: (PreferredStreamQuality) -> Unit = {},
    onToggleDirectFloatPcmBypass: (Boolean) -> Unit = {},
    onSelectCrossfadeDuration: (Int) -> Unit = {},
    onClearStreamCache: () -> Unit = {},
    onSelectThemeMode: (ThemeMode) -> Unit = {},
    onSelectThemeAccent: (ThemeAccent) -> Unit = {},
    onToggleDynamicColor: (Boolean) -> Unit = {},
    onSelectCornerStyle: (ThemeCornerStyle) -> Unit = {},
    onSelectBackdropStyle: (PlayerBackdropStyle) -> Unit = {},
    onToggleGlassmorphism: (Boolean) -> Unit = {},
    onOpenAccountSheet: () -> Unit = {},
    activeExtensionsSummary: String = "0 registries • Add Mornye .sflx providers",
    hasActiveExtensions: Boolean = false,
    onOpenExtensionManager: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showSettingsOverlay by rememberSaveable { mutableStateOf(false) }
    var streamCacheClearedNote by remember { mutableStateOf(false) }
    var showCrossfadeSheet by remember { mutableStateOf(false) }
    var lastBassStrength by remember { mutableIntStateOf(eqState.bassBoostStrength) }
    LaunchedEffect(eqState.activePreset) {
        lastBassStrength = eqState.bassBoostStrength
    }

    val view = LocalView.current
    val context = LocalContext.current
    val tokens = LocalSonoraTokens.current
    val primary = MaterialTheme.colorScheme.primary
    val bottomClearance = LocalAppBottomChromePadding.current

    val density = LocalDensity.current
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val headerTopPadding = with(density) {
        if (headerHeightPx > 0) headerHeightPx.toDp() + 8.dp else 96.dp
    }
    val listState = rememberLazyListState()
    val isHeaderCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 16
        }
    }

    BackHandler(enabled = showSettingsOverlay) {
        showSettingsOverlay = false
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Dedicated Studio DSP Console (Equalizer + Sub-Bass only)
        LiquidGlassBackdropHost(
            modifier = Modifier.fillMaxSize(),
            backdropContent = {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(
                        top = headerTopPadding,
                        bottom = bottomClearance
                    )
                ) {
                    // Card 1: Equalizer (Toggle + 5-Band Spline Graph + Presets)
                    item(key = "eq_studio_card") {
                        Surface(
                            shape = RoundedCornerShape(tokens.cardCornerRadius),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(tokens.chipCornerRadius))
                                                .background(primary.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.GraphicEq,
                                                contentDescription = null,
                                                tint = primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "Equalizer",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Switch(
                                        checked = eqState.isEnabled,
                                        onCheckedChange = { checked ->
                                            MixaHaptics.toggle(view, checked)
                                            onToggleEq(checked)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                            checkedTrackColor = primary
                                        ),
                                        modifier = Modifier.testTag("eq_master_switch")
                                    )
                                }

                                InteractiveEqResponseGraph(
                                    bands = eqState.bands,
                                    enabled = eqState.isEnabled,
                                    onBandLevelChanged = onBandLevelChanged
                                )

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(
                                        EqPreset.entries.filter { it != EqPreset.CUSTOM },
                                        key = { it.name }
                                    ) { preset ->
                                        LiquidGlassFilterChip(
                                            selected = eqState.activePreset == preset,
                                            onClick = {
                                                EqSnapHelper.performStepTickHaptic(view)
                                                onSelectPreset(preset)
                                            },
                                            modifier = Modifier.testTag("eq_preset_${preset.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = preset.displayName,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Card 2: Sub-Bass (Clean title, monospace readout, slider)
                    item(key = "sub_bass_card") {
                        Surface(
                            shape = RoundedCornerShape(tokens.cardCornerRadius),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val bassPct = eqState.bassBoostStrength / 10
                                val bassAccent = MaterialTheme.colorScheme.onSurface
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Sub-Bass",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$bassPct%",
                                        style = SonoraMonoTelemetryStyle,
                                        color = primary
                                    )
                                }
                                Slider(
                                    value = eqState.bassBoostStrength.toFloat(),
                                    onValueChange = { raw ->
                                        val nextStrength = raw.toInt().coerceIn(0, 1000)
                                        val bassSpec = EqSnapHelper.evaluateBassHaptic(
                                            previousStrength = lastBassStrength,
                                            newStrength = nextStrength
                                        )
                                        if (bassSpec.shouldTrigger) {
                                            lastBassStrength = nextStrength
                                            EqSnapHelper.dispatchBassHaptic(context, view, bassSpec)
                                        }
                                        onBassBoostChanged(nextStrength)
                                    },
                                    valueRange = 0f..1000f,
                                    colors = SliderDefaults.colors(
                                        thumbColor = bassAccent,
                                        activeTrackColor = bassAccent,
                                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                    ),
                                    modifier = Modifier.testTag("bass_boost_slider")
                                )
                            }
                        }
                    }
                }
            },
            overlayContent = {
                NitroCollapsibleLargeTitleHeader(
                    overline = null,
                    title = "Studio",
                    subtitle = null,
                    isCollapsed = isHeaderCollapsed,
                    onMeasuredHeightPx = { headerHeightPx = it },
                    actions = {
                        LiquidGlassIconButton(
                            onClick = {
                                MixaHaptics.tap(view)
                                showSettingsOverlay = true
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("studio_open_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    },
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        )

        // Dedicated Settings View (triggered by top-right gear icon)
        AnimatedVisibility(
            visible = showSettingsOverlay,
            enter = slideInHorizontally(
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                initialOffsetX = { it / 3 }
            ) + fadeIn(tween(200)),
            exit = slideOutHorizontally(
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                targetOffsetX = { it / 3 }
            ) + fadeOut(tween(160)),
            modifier = Modifier.fillMaxSize()
        ) {
            SettingsOverlayView(
                userSettings = userSettings,
                activeExtensionsSummary = activeExtensionsSummary,
                hasActiveExtensions = hasActiveExtensions,
                streamCacheClearedNote = streamCacheClearedNote,
                bottomClearance = bottomClearance,
                onBack = { showSettingsOverlay = false },
                onOpenAccountSheet = onOpenAccountSheet,
                onOpenExtensionManager = onOpenExtensionManager,
                onSelectThemeMode = onSelectThemeMode,
                onSelectThemeAccent = onSelectThemeAccent,
                onToggleDynamicColor = onToggleDynamicColor,
                onSelectCornerStyle = onSelectCornerStyle,
                onSelectBackdropStyle = onSelectBackdropStyle,
                onToggleGlassmorphism = onToggleGlassmorphism,
                onToggleAutoRadio = onToggleAutoRadio,
                onTogglePreferOpus = onTogglePreferOpus,
                onToggleAutoSkipBroken = onToggleAutoSkipBroken,
                onToggleDirectFloatPcmBypass = onToggleDirectFloatPcmBypass,
                onSelectPreferredStreamQuality = onSelectPreferredStreamQuality,
                onOpenCrossfadeSheet = { showCrossfadeSheet = true },
                onClearStreamCache = {
                    onClearStreamCache()
                    streamCacheClearedNote = true
                }
            )
        }
    }

    if (showCrossfadeSheet) {
        CrossfadeSettingsSheet(
            currentDurationSeconds = userSettings.crossfadeDurationSeconds,
            onSelectDurationSeconds = onSelectCrossfadeDuration,
            onDismiss = { showCrossfadeSheet = false }
        )
    }
}

@Composable
private fun SettingsOverlayView(
    userSettings: UserAudioSettings,
    activeExtensionsSummary: String,
    hasActiveExtensions: Boolean,
    streamCacheClearedNote: Boolean,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onOpenAccountSheet: () -> Unit,
    onOpenExtensionManager: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectThemeAccent: (ThemeAccent) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectCornerStyle: (ThemeCornerStyle) -> Unit,
    onSelectBackdropStyle: (PlayerBackdropStyle) -> Unit,
    onToggleGlassmorphism: (Boolean) -> Unit,
    onToggleAutoRadio: (Boolean) -> Unit,
    onTogglePreferOpus: (Boolean) -> Unit,
    onToggleAutoSkipBroken: (Boolean) -> Unit,
    onToggleDirectFloatPcmBypass: (Boolean) -> Unit,
    onSelectPreferredStreamQuality: (PreferredStreamQuality) -> Unit,
    onOpenCrossfadeSheet: () -> Unit,
    onClearStreamCache: () -> Unit
) {
    val view = LocalView.current
    val tokens = LocalSonoraTokens.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val headerInk = if (tokens.isDark) Color.White else MaterialTheme.colorScheme.onSurface

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("settings_overlay_root")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    MixaHaptics.tap(view)
                    onBack()
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to Studio",
                    tint = headerInk
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = headerInk
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(
                top = 8.dp,
                bottom = bottomClearance
            )
        ) {
            item(key = "ytm_account_card") {
                Surface(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(tokens.chipCornerRadius))
                                    .background(
                                        if (userSettings.isYoutubeSignedIn) {
                                            tokens.emeraldAccent.copy(alpha = 0.16f)
                                        } else {
                                            secondary.copy(alpha = 0.16f)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (userSettings.isYoutubeSignedIn) {
                                        Icons.Rounded.VerifiedUser
                                    } else {
                                        Icons.Rounded.AccountCircle
                                    },
                                    contentDescription = null,
                                    tint = if (userSettings.isYoutubeSignedIn) tokens.emeraldAccent else secondary
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "YouTube Music Account",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (userSettings.isYoutubeSignedIn) {
                                        userSettings.ytAccountLabel ?: "Premium session active"
                                    } else {
                                        "Sign in to sync your songs & mixes"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (userSettings.isYoutubeSignedIn) {
                                        tokens.emeraldAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LiquidGlassSecondaryButton(
                            onClick = onOpenAccountSheet,
                            modifier = Modifier.testTag("eq_open_account_button")
                        ) {
                            Text(
                                if (userSettings.isYoutubeSignedIn) "Manage" else "Sign In",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            item(key = "extensions_hub_card") {
                Surface(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(tokens.chipCornerRadius))
                                    .background(
                                        if (hasActiveExtensions) {
                                            tokens.emeraldAccent.copy(alpha = 0.16f)
                                        } else {
                                            primary.copy(alpha = 0.16f)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Extension,
                                    contentDescription = null,
                                    tint = if (hasActiveExtensions) tokens.emeraldAccent else primary
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Extensions & Repositories",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = activeExtensionsSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (hasActiveExtensions) {
                                        tokens.emeraldAccent
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        LiquidGlassSecondaryButton(
                            onClick = onOpenExtensionManager,
                            modifier = Modifier.testTag("open_extension_manager_button")
                        ) {
                            Text("Manage", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            item(key = "app_customization_card") {
                AppCustomizationSettingsCard(
                    userSettings = userSettings,
                    onSelectThemeMode = onSelectThemeMode,
                    onSelectThemeAccent = onSelectThemeAccent,
                    onToggleDynamicColor = onToggleDynamicColor,
                    onSelectCornerStyle = onSelectCornerStyle,
                    onSelectBackdropStyle = onSelectBackdropStyle,
                    onToggleGlassmorphism = onToggleGlassmorphism
                )
            }

            item(key = "stream_engine_prefs") {
                Surface(
                    shape = RoundedCornerShape(tokens.cardCornerRadius),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Playback Engine",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        SettingsToggleRow(
                            title = "Auto-Radio Continuation",
                            subtitle = "Fetch related tracks automatically near queue end",
                            checked = userSettings.autoRadioEnabled,
                            onCheckedChange = onToggleAutoRadio,
                            tag = "auto_radio_setting_switch"
                        )

                        SettingsToggleRow(
                            title = "Prefer Opus/WebM Audio",
                            subtitle = "Prioritize Opus over AAC when resolving streams",
                            checked = userSettings.preferOpusStream,
                            onCheckedChange = onTogglePreferOpus,
                            tag = "prefer_opus_setting_switch"
                        )

                        SettingsToggleRow(
                            title = "Auto-Skip Unplayable Tracks",
                            subtitle = "Advance to next queued track if recovery fails",
                            checked = userSettings.autoSkipBrokenTracks,
                            onCheckedChange = onToggleAutoSkipBroken,
                            tag = "auto_skip_broken_switch"
                        )

                        SettingsToggleRow(
                            title = "Float PCM Direct (Bypass EQ on Hi-Res)",
                            subtitle = "Keep 32-bit float PCM bit-transparent on lossless tracks",
                            checked = userSettings.directFloatPcmBypassEq,
                            onCheckedChange = onToggleDirectFloatPcmBypass,
                            tag = "direct_float_pcm_bypass_switch"
                        )

                        val crossfadeSec = userSettings.crossfadeDurationSeconds
                        val isGaplessMode = crossfadeSec == 0
                        Surface(
                            shape = RoundedCornerShape(tokens.chipCornerRadius),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(tokens.chipCornerRadius))
                                .hapticClickable { onOpenCrossfadeSheet() }
                                .testTag("crossfade_settings_menu_item")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isGaplessMode) {
                                                    tokens.emeraldAccent.copy(alpha = 0.16f)
                                                } else {
                                                    primary.copy(alpha = 0.16f)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isGaplessMode) Icons.Rounded.AllInclusive else Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = if (isGaplessMode) tokens.emeraldAccent else primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = "Audio Crossfade & Gapless",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = if (isGaplessMode) {
                                                "Gapless continuous playback"
                                            } else {
                                                "${crossfadeSec}s overlap"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (isGaplessMode) "Gapless" else "${crossfadeSec}s",
                                        style = SonoraMonoTelemetryStyle,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Configure crossfade duration",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Stream Quality Policy",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = userSettings.preferredStreamQuality.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PreferredStreamQuality.entries, key = { it.name }) { quality ->
                                    val selected = userSettings.preferredStreamQuality == quality
                                    LiquidGlassFilterChip(
                                        selected = selected,
                                        onClick = { onSelectPreferredStreamQuality(quality) },
                                        modifier = Modifier.testTag("stream_quality_policy_${quality.name.lowercase()}")
                                    ) {
                                        Text(
                                            text = quality.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(tokens.chipCornerRadius),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Stream URL Cache",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (streamCacheClearedNote) {
                                            "Cleared cached stream tokens"
                                        } else {
                                            "Reset cached stream URLs and cooldowns"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (streamCacheClearedNote) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                LiquidGlassSecondaryButton(
                                    onClick = onClearStreamCache,
                                    modifier = Modifier.testTag("clear_stream_cache_button")
                                ) {
                                    Text("Clear", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            if (MixaBuildChannel.isExperimental) {
                item(key = "experimental_lab_card") {
                    ExperimentalLabSettingsCard()
                }
            }

            item(key = "about_app_card") {
                AboutAppSettingsCard()
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    val view = LocalView.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { next ->
                MixaHaptics.toggle(view, next)
                onCheckedChange(next)
            },
            modifier = Modifier.testTag(tag)
        )
    }
}
