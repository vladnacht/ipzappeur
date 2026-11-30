package io.github.vladnacht.ipzappeur.ui.common

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * True on a phone or tablet: a touchscreen and no TV launcher. It only ever adds things
 * (buttons to tap, no remote-key hints); the remote and the keyboard keep working everywhere.
 */
val LocalTouchUi = staticCompositionLocalOf { false }

/** Keeps content clear of a phone's notch and system bars. On a TV there is nothing to avoid. */
@Composable
fun Modifier.safeArea(): Modifier = windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
