package com.example.ui.theme

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Indicates whether Mixa is currently rendered in its 3-segment horizontal split layout
 * (Left Nav Rail + Middle Browsing Square + Right Persistent Now Playing Square).
 */
val LocalHorizontalSplitMode = compositionLocalOf { false }

/**
 * Recommended bottom content padding for scrollable browsing screens.
 * - Portrait (bottom dock + floating tab bar): 210.dp
 * - Portrait tablet (left nav rail + bottom dock): 118.dp
 * - Horizontal 3-segment split (no bottom chrome over browsing pane): 24.dp
 */
val LocalAppBottomChromePadding = compositionLocalOf<Dp> { 210.dp }
