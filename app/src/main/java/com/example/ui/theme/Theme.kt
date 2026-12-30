package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class TransitStatusColors(
    val synced: Color,
    val syncedBg: Color,
    val pending: Color,
    val pendingBg: Color,
    val alert: Color,
    val alertBg: Color,
    val info: Color,
    val infoBg: Color,
    val heroSurface: Color,
    val heroOnSurface: Color,
    val heroMuted: Color,
    val amberAccent: Color
)

private val LightStatusColors = TransitStatusColors(
    synced = SyncedGreen,
    syncedBg = SyncedGreenBg,
    pending = PendingAmber,
    pendingBg = PendingAmberBg,
    alert = AlertCrimson,
    alertBg = AlertCrimsonBg,
    info = InfoBlue,
    infoBg = InfoBlueBg,
    heroSurface = MidnightNavy,
    heroOnSurface = PureWhite,
    heroMuted = Slate400,
    amberAccent = SignalAmber
)

private val DarkStatusColors = TransitStatusColors(
    synced = SyncedGreenDark,
    syncedBg = SyncedGreenBgDark,
    pending = SignalAmberDark,
    pendingBg = PendingAmberBgDark,
    alert = AlertCrimsonDark,
    alertBg = AlertCrimsonBgDark,
    info = InfoBlueDark,
    infoBg = InfoBlueBgDark,
    heroSurface = Color(0xFF060B16),
    heroOnSurface = PureWhite,
    heroMuted = Slate400,
    amberAccent = SignalAmberDark
)

val LocalTransitStatusColors = staticCompositionLocalOf { LightStatusColors }

private val LightColorScheme = lightColorScheme(
    primary = MidnightNavy,
    onPrimary = PureWhite,
    primaryContainer = SignalAmberLight,
    onPrimaryContainer = SignalAmberDeep,
    secondary = SignalAmberDeep,
    onSecondary = PureWhite,
    secondaryContainer = SignalAmberLight,
    onSecondaryContainer = SignalAmberDeep,
    tertiary = SyncedGreen,
    onTertiary = PureWhite,
    background = CanvasLight,
    onBackground = MidnightNavy,
    surface = PureWhite,
    onSurface = MidnightNavy,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate600,
    outline = Slate200,
    outlineVariant = Slate100,
    error = AlertCrimson,
    onError = PureWhite,
    errorContainer = AlertCrimsonBg,
    onErrorContainer = AlertCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = SignalAmberDark,
    onPrimary = MidnightNavy,
    primaryContainer = Color(0xFF452C08),
    onPrimaryContainer = SignalAmberLight,
    secondary = Slate400,
    onSecondary = MidnightNavy,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkOnSurface,
    tertiary = SyncedGreenDark,
    onTertiary = MidnightNavy,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Slate400,
    outline = DarkOutline,
    outlineVariant = Slate800,
    error = AlertCrimsonDark,
    onError = MidnightNavy,
    errorContainer = AlertCrimsonBgDark,
    onErrorContainer = AlertCrimsonDark
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun PYStationSyncTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    CompositionLocalProvider(LocalTransitStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
