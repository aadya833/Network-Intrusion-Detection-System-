package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val SentinelDarkColorScheme = darkColorScheme(
    primary = SignalCyan,
    onPrimary = SlateOnDark,
    primaryContainer = SignalCyanContainer,
    onPrimaryContainer = SignalCyan,
    secondary = RadarEmerald,
    onSecondary = SlateOnDark,
    secondaryContainer = RadarEmeraldContainer,
    onSecondaryContainer = RadarEmerald,
    tertiary = TelemetryIndigo,
    onTertiary = SlateOnDark,
    tertiaryContainer = TelemetryIndigoContainer,
    onTertiaryContainer = TelemetryIndigo,
    background = ObsidianCanvas,
    onBackground = IcePrimary,
    surface = CarbonSurface,
    onSurface = IcePrimary,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = SlateSecondary,
    surfaceContainerLowest = ObsidianDeep,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = GraphiteCard,
    surfaceContainerHigh = GraphiteCardElevated,
    surfaceContainerHighest = HairlineBorder,
    outline = HairlineBorder,
    outlineVariant = HairlineBorderSubtle,
    error = SeverityCritical,
    onError = IcePrimary,
    errorContainer = SeverityCriticalContainer,
    onErrorContainer = SeverityCritical
)

@Composable
fun SentinelWatchTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = false
            insetsController.isAppearanceLightNavigationBars = false
        }
    }

    MaterialTheme(
        colorScheme = SentinelDarkColorScheme,
        typography = SentinelTypography,
        shapes = SentinelShapes,
        content = content
    )
}
