package com.plutusoft.livepulse.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Text-safe status colors — the container/on-container pair per status, picked
 * for the active theme. Single `Status*` tokens stay correct for non-text
 * decoration at passing sizes, but any status used AS TEXT (badge labels, chip
 * text, icon tints on tinted surfaces) must come from here: the plain tokens
 * cannot pass WCAG AA in both themes (e.g. amber on light stone 1.9:1).
 * Generated tokens live in Color.kt (scripts/palettes.yml is the source).
 */
object StatusTokens {

    val activeContainer: Color
        @Composable get() = if (isSystemInDarkTheme()) StatusActiveContainerDark else StatusActiveContainerLight

    val onActiveContainer: Color
        @Composable get() = if (isSystemInDarkTheme()) StatusActiveOnDark else StatusActiveOnLight

    val maybeContainer: Color
        @Composable get() = if (isSystemInDarkTheme()) StatusMaybeContainerDark else StatusMaybeContainerLight

    val onMaybeContainer: Color
        @Composable get() = if (isSystemInDarkTheme()) StatusMaybeOnDark else StatusMaybeOnLight

    val endingContainer: Color
        @Composable get() = if (isSystemInDarkTheme()) StatusEndingContainerDark else StatusEndingContainerLight

    val onEndingContainer: Color
        @Composable get() = if (isSystemInDarkTheme()) StatusEndingOnDark else StatusEndingOnLight

    val closedContainer: Color
        @Composable get() = if (isSystemInDarkTheme()) StatusClosedContainerDark else StatusClosedContainerLight

    val onClosedContainer: Color
        @Composable get() = if (isSystemInDarkTheme()) StatusClosedOnDark else StatusClosedOnLight
}
