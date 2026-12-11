package com.example.ui.components.nitro

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.glass.LiquidGlassSpec
import com.example.ui.components.glass.liquidGlassSurface
import com.example.ui.theme.LocalSonoraTokens
import com.example.ui.theme.MixaHaptics

/**
 * Glass material variants adapted from `nitro-ui-glass` (`effect` prop):
 * - [Regular]: Standard translucent smoked glass surface for containers & headers.
 * - [Clear]: Lighter optical glass with higher backdrop translucency.
 * - [Interactive]: Touch-reactive glass with spring depth & specular highlight.
 * - [Prominent]: High-contrast Liquid Glass for primary CTAs & floating chrome.
 * - [TabBar]: Ultra-sleek floating navigation capsule glass (`nitro-ui-navigation`).
 */
enum class NitroGlassEffect {
    Regular,
    Clear,
    Interactive,
    Prominent,
    TabBar
}

private fun NitroGlassEffect.toLiquidGlassSpec(): LiquidGlassSpec = when (this) {
    NitroGlassEffect.Regular -> LiquidGlassSpec.SecondaryButton
    NitroGlassEffect.Clear -> LiquidGlassSpec.ChipUnselected
    NitroGlassEffect.Interactive -> LiquidGlassSpec.ChipSelected
    NitroGlassEffect.Prominent -> LiquidGlassSpec.PrimaryButton
    NitroGlassEffect.TabBar -> LiquidGlassSpec(
        fresnelIntensity = 0.88f,
        fresnelPower = 2.0f,
        glareIntensity = 0.56f,
        glareAngleDeg = -58f,
        dispersionStrength = 0.90f,
        bezelThicknessFraction = 0.30f,
        baseFillTop = Color(0xD9101014),
        baseFillBottom = Color(0xEB07070A),
        lensTintTop = Color(0x8E101016),
        lensTintBottom = Color(0xB4060609),
        innerGlowAlpha = 0.08f,
        backLightIntensity = 0.44f,
        lensRefractionStrength = 1.05f
    )
}

/**
 * Native Compose adaptation of `nitro-ui-glass`'s `<GlassView />`.
 * Renders continuous-curve Liquid Glass backed by hardware AGSL refraction on Android 13+,
 * hardware magnification on Android 12, and crash-free translucent smoked glass on Android 7–11.
 */
@Composable
fun NitroGlassView(
    modifier: Modifier = Modifier,
    effect: NitroGlassEffect = NitroGlassEffect.Regular,
    cornerRadius: Dp = 20.dp,
    interactive: Boolean = false,
    selected: Boolean = false,
    tintColor: Color = Color.Transparent,
    elevation: Dp = 10.dp,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    var isTouched by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (interactive && isTouched) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "nitro_glass_scale"
    )
    val baseSpec = remember(effect) { effect.toLiquidGlassSpec() }

    Box(
        modifier = modifier
            .then(
                if (interactive) {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                isTouched = event.changes.any { it.pressed }
                            }
                        }
                    }
                } else {
                    Modifier
                }
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .liquidGlassSurface(
                spec = baseSpec,
                cornerRadius = cornerRadius,
                isPressed = interactive && isTouched,
                isSelected = selected,
                elevation = elevation
            )
            .then(
                if (tintColor.alpha > 0.001f) {
                    Modifier.background(tintColor, RoundedCornerShape(cornerRadius))
                } else {
                    Modifier
                }
            ),
        contentAlignment = contentAlignment,
        content = content
    )
}

@Immutable
data class NitroTabItem(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

/**
 * Floating Liquid Glass bottom tab capsule inspired by `nitro-ui-navigation` + `nitro-ui-glass`.
 * Features a spring-driven sliding translucent pill indicator over a full-pill glass dock so
 * scrolling content flows seamlessly behind both the mini-player and tab bar.
 */
@Composable
fun NitroFloatingTabBar(
    items: List<NitroTabItem>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val view = LocalView.current
    val tokens = LocalSonoraTokens.current
    val glassEnabled = tokens.glassmorphismEnabled
    val safeSelectedIndex = selectedIndex.coerceIn(0, items.lastIndex)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .height(62.dp)
            .liquidGlassSurface(
                spec = remember { NitroGlassEffect.TabBar.toLiquidGlassSpec() },
                cornerRadius = 999.dp,
                isPressed = false,
                isSelected = false,
                elevation = if (glassEnabled) 16.dp else 4.dp
            )
            .padding(horizontal = 5.dp, vertical = 5.dp)
            .testTag("nitro_floating_tab_bar")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val slotWidth = maxWidth / items.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * safeSelectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "nitro_tab_indicator_x"
            )

            // Sliding active capsule (frosted glass or clean Simple Palette primaryContainer)
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .then(
                        if (glassEnabled) {
                            Modifier
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.18f),
                                            Color.White.copy(alpha = 0.10f)
                                        )
                                    )
                                )
                                .border(
                                    width = 0.6.dp,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.34f),
                                            Color.White.copy(alpha = 0.08f)
                                        )
                                    ),
                                    shape = CircleShape
                                )
                        } else {
                            Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                        }
                    )
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == safeSelectedIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()
                    val itemScale by animateFloatAsState(
                        targetValue = if (isPressed) 0.92f else 1f,
                        animationSpec = spring(
                            dampingRatio = 0.68f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "nitro_tab_scale_${item.id}"
                    )
                    val selectedColor = if (glassEnabled) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                    val unselectedColor = if (glassEnabled) Color.White.copy(alpha = 0.56f) else MaterialTheme.colorScheme.onSurfaceVariant
                    val contentTint by animateColorAsState(
                        targetValue = if (isSelected) selectedColor else unselectedColor,
                        animationSpec = tween(180),
                        label = "nitro_tab_tint_${item.id}"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            }
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(color = Color.White, bounded = true),
                                role = Role.Tab
                            ) {
                                MixaHaptics.confirm(view)
                                onSelectIndex(index)
                            }
                            .testTag(item.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = contentTint,
                                modifier = Modifier.size(21.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 10.5.sp,
                                    lineHeight = 12.sp,
                                    letterSpacing = (-0.1).sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = contentTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Floating Nitro Glass Navigation Rail for tablets & foldables (`>= 600.dp`).
 */
@Composable
fun NitroFloatingNavRail(
    items: List<NitroTabItem>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val view = LocalView.current
    val tokens = LocalSonoraTokens.current
    val glassEnabled = tokens.glassmorphismEnabled
    val safeSelectedIndex = selectedIndex.coerceIn(0, items.lastIndex)

    BoxWithConstraints(
        modifier = modifier.testTag("nitro_floating_nav_rail_container")
    ) {
        val isCompactHeight = maxHeight < 440.dp
        val railWidth = if (isCompactHeight) 68.dp else 78.dp
        val outerVerticalPad = if (isCompactHeight) 4.dp else 12.dp
        val innerVerticalPad = if (isCompactHeight) 6.dp else 10.dp
        val itemGap = if (isCompactHeight) 4.dp else 6.dp
        val availableForItems = (maxHeight - outerVerticalPad * 2 - innerVerticalPad * 2 - itemGap * (items.size - 1))
            .coerceAtLeast(42.dp * items.size)
        val itemHeight = (availableForItems / items.size).coerceIn(44.dp, 58.dp)

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(
                    start = if (isCompactHeight) 8.dp else 12.dp,
                    top = outerVerticalPad,
                    bottom = outerVerticalPad,
                    end = if (isCompactHeight) 2.dp else 6.dp
                )
                .width(railWidth)
                .liquidGlassSurface(
                    spec = remember { NitroGlassEffect.TabBar.toLiquidGlassSpec() },
                    cornerRadius = if (isCompactHeight) 24.dp else 28.dp,
                    isPressed = false,
                    isSelected = false,
                    elevation = if (glassEnabled) 14.dp else 4.dp
                )
                .padding(vertical = innerVerticalPad, horizontal = 5.dp)
                .testTag("nitro_floating_nav_rail"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(itemGap, Alignment.CenterVertically)
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = index == safeSelectedIndex
                val selectedColor = if (glassEnabled) Color.White else MaterialTheme.colorScheme.onPrimaryContainer
                val unselectedColor = if (glassEnabled) Color.White.copy(alpha = 0.56f) else MaterialTheme.colorScheme.onSurfaceVariant
                val contentTint by animateColorAsState(
                    targetValue = if (isSelected) selectedColor else unselectedColor,
                    animationSpec = tween(180),
                    label = "nitro_rail_tint_${item.id}"
                )
                val itemInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight)
                        .clip(RoundedCornerShape(if (isCompactHeight) 16.dp else 20.dp))
                        .then(
                            if (isSelected) {
                                if (glassEnabled) {
                                    Modifier
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .border(
                                            width = 0.6.dp,
                                            color = Color.White.copy(alpha = 0.28f),
                                            shape = RoundedCornerShape(if (isCompactHeight) 16.dp else 20.dp)
                                        )
                                } else {
                                    Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                                }
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = itemInteraction,
                            indication = if (glassEnabled) null else ripple(bounded = true),
                            role = Role.Tab
                        ) {
                            MixaHaptics.confirm(view)
                            onSelectIndex(index)
                        }
                        .testTag(item.testTag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = contentTint,
                            modifier = Modifier.size(if (isCompactHeight) 19.dp else 22.dp)
                        )
                        Spacer(modifier = Modifier.height(if (isCompactHeight) 2.dp else 3.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = if (isCompactHeight) 9.sp else 10.sp,
                                lineHeight = if (isCompactHeight) 10.sp else 12.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = contentTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Collapsible Large-Title Navigation Header modeled after `nitro-ui-navigation` (`largeTitle: true`).
 * At scroll top, renders a clean, open large display title with optional overline/subtitle and
 * trailing Liquid Glass actions. On scroll, smoothly transitions into a sleek translucent inline
 * glass header bar with a crisp 0.5dp specular divider.
 */
@Composable
fun NitroCollapsibleLargeTitleHeader(
    title: String,
    isCollapsed: Boolean,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    overline: String? = null,
    onMeasuredHeightPx: ((Int) -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val barBgAlpha by animateFloatAsState(
        targetValue = if (isCollapsed) 0.90f else 0.72f,
        animationSpec = tween(220),
        label = "nitro_header_bg_alpha"
    )
    val hairlineAlpha by animateFloatAsState(
        targetValue = if (isCollapsed) 0.12f else 0f,
        animationSpec = tween(220),
        label = "nitro_header_hairline"
    )
    val topSpacer by animateDpAsState(
        targetValue = if (isCollapsed) 6.dp else 10.dp,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium),
        label = "nitro_header_top_spacer"
    )
    val titleBottomGap by animateDpAsState(
        targetValue = if (isCollapsed) 6.dp else 10.dp,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium),
        label = "nitro_header_gap"
    )

    val tokens = LocalSonoraTokens.current
    val glassEnabled = tokens.glassmorphismEnabled
    val headerBaseColor = if (glassEnabled && tokens.isDark) Color.Black else MaterialTheme.colorScheme.background
    val titleColor = if (glassEnabled && tokens.isDark) Color.White else MaterialTheme.colorScheme.onBackground
    val dividerTint = if (glassEnabled) Color.White.copy(alpha = hairlineAlpha) else MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (glassEnabled) {
                    Modifier.background(
                        Brush.verticalGradient(
                            0.0f to headerBaseColor.copy(alpha = barBgAlpha),
                            0.78f to headerBaseColor.copy(alpha = if (isCollapsed) 0.84f else 0.44f),
                            1.0f to Color.Transparent
                        )
                    )
                } else {
                    Modifier.background(headerBaseColor)
                }
            )
            .then(
                if (onMeasuredHeightPx != null) {
                    Modifier.onSizeChanged { onMeasuredHeightPx(it.height) }
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(topSpacer))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                ) {
                    AnimatedVisibility(
                        visible = !isCollapsed && !overline.isNullOrBlank(),
                        enter = fadeIn(tween(160)),
                        exit = fadeOut(tween(120))
                    ) {
                        Text(
                            text = overline.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }

                    Text(
                        text = title,
                        style = if (isCollapsed) {
                            MaterialTheme.typography.titleLarge.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.35).sp
                            )
                        } else {
                            MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 31.sp,
                                lineHeight = 35.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.75).sp
                            )
                        },
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    AnimatedVisibility(
                        visible = !isCollapsed && !subtitle.isNullOrBlank(),
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(120))
                    ) {
                        Text(
                            text = subtitle.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }

            if (bottomContent != null) {
                Spacer(modifier = Modifier.height(titleBottomGap))
                bottomContent()
            } else {
                Spacer(modifier = Modifier.height(titleBottomGap))
            }
        }

        if (hairlineAlpha > 0.005f || !glassEnabled) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = dividerTint
            )
        }
    }
}

/**
 * Floating pill-shaped Nitro Glass search field matching native `nitro-ui` TextInput styling.
 */
@Composable
fun NitroSearchCapsule(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    inputTestTag: String = "nitro_search_input",
    clearTestTag: String = "nitro_search_clear",
    onFocusChanged: ((Boolean) -> Unit)? = null
) {
    val view = LocalView.current
    val tokens = LocalSonoraTokens.current
    val glassEnabled = tokens.glassmorphismEnabled
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    androidx.compose.runtime.LaunchedEffect(isFocused) {
        onFocusChanged?.invoke(isFocused)
    }
    val borderAlpha by animateFloatAsState(
        targetValue = if (isFocused) 0.34f else 0.14f,
        animationSpec = tween(180),
        label = "nitro_search_border"
    )
    val contentFg = if (glassEnabled) Color.White else MaterialTheme.colorScheme.onSurface
    val mutedFg = if (glassEnabled) Color.White.copy(alpha = 0.44f) else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (glassEnabled) {
        Color.White.copy(alpha = borderAlpha)
    } else if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    NitroGlassView(
        effect = if (isFocused) NitroGlassEffect.Interactive else NitroGlassEffect.Clear,
        cornerRadius = 999.dp,
        interactive = false,
        selected = isFocused,
        elevation = if (!glassEnabled) 0.dp else if (isFocused) 10.dp else 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .border(
                width = if (isFocused) 1.dp else 0.75.dp,
                color = borderColor,
                shape = CircleShape
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = if (isFocused) contentFg.copy(alpha = 0.92f) else mutedFg,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    interactionSource = interactionSource,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = contentFg,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(contentFg),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            MixaHaptics.confirm(view)
                            onSearch()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(inputTestTag)
                )
            }
            if (value.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(contentFg.copy(alpha = 0.14f))
                        .clickable {
                            MixaHaptics.tap(view)
                            onClear()
                        }
                        .testTag(clearTestTag),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = contentFg.copy(alpha = 0.86f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

/**
 * Clean native inset grouped card container (`cornerCurve: continuous`, 0.5dp specular rim)
 * matching NitroUI's minimalist, razor-crisp layout primitives.
 */
@Composable
fun NitroGroupedCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderAlpha: Float = 0.09f,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalSonoraTokens.current
    val shape = RoundedCornerShape(cornerRadius)
    val rimColor = if (tokens.glassmorphismEnabled) {
        Color.White.copy(alpha = borderAlpha)
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .border(
                width = if (tokens.glassmorphismEnabled) 0.5.dp else 1.dp,
                color = rimColor,
                shape = shape
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun NitroSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val tokens = LocalSonoraTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 0.85.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (tokens.glassmorphismEnabled) Color.White.copy(alpha = 0.52f) else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        trailing?.invoke()
    }
}

@Composable
fun NitroInsetDivider(
    modifier: Modifier = Modifier,
    startIndent: Dp = 14.dp
) {
    val tokens = LocalSonoraTokens.current
    HorizontalDivider(
        modifier = modifier.padding(start = startIndent),
        thickness = 0.5.dp,
        color = if (tokens.glassmorphismEnabled) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant
    )
}
