package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = TealOnPrimaryDark,
    primaryContainer = TealPrimaryContainerDark,
    onPrimaryContainer = TealOnPrimaryContainerDark,
    secondary = BrassSecondaryDark,
    onSecondary = BrassOnSecondaryDark,
    secondaryContainer = BrassSecondaryContainerDark,
    onSecondaryContainer = BrassOnSecondaryContainerDark,
    tertiary = SageTertiaryDark,
    onTertiary = SageOnTertiaryDark,
    tertiaryContainer = SageTertiaryContainerDark,
    onTertiaryContainer = SageOnTertiaryContainerDark,
    background = DeskBackgroundDark,
    onBackground = InkOnBackgroundDark,
    surface = PaperSurfaceDark,
    onSurface = InkOnBackgroundDark,
    surfaceVariant = DeskSurfaceVariantDark,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = DeskBackgroundDark,
    surfaceContainerLow = DeskSurfaceContainerDark,
    surfaceContainer = DeskSurfaceContainerDark,
    surfaceContainerHigh = DeskSurfaceContainerHighDark,
    surfaceContainerHighest = DeskSurfaceVariantDark,
    outline = HairlineOutlineDark,
    outlineVariant = HairlineOutlineVariantDark,
    error = ErrorDark,
    errorContainer = ErrorContainerDark,
)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealPrimaryContainer,
    onPrimaryContainer = TealOnPrimaryContainer,
    secondary = BrassSecondary,
    onSecondary = BrassOnSecondary,
    secondaryContainer = BrassSecondaryContainer,
    onSecondaryContainer = BrassOnSecondaryContainer,
    tertiary = SageTertiary,
    onTertiary = SageOnTertiary,
    tertiaryContainer = SageTertiaryContainer,
    onTertiaryContainer = SageOnTertiaryContainer,
    background = DeskBackgroundLight,
    onBackground = InkOnBackgroundLight,
    surface = PaperSurfaceLight,
    onSurface = InkOnBackgroundLight,
    surfaceVariant = DeskSurfaceVariantLight,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerLowest = PaperSurfaceLight,
    surfaceContainerLow = DeskBackgroundLight,
    surfaceContainer = DeskSurfaceContainerLight,
    surfaceContainerHigh = DeskSurfaceContainerHighLight,
    surfaceContainerHighest = DeskSurfaceVariantLight,
    outline = HairlineOutlineLight,
    outlineVariant = HairlineOutlineVariantLight,
    error = ErrorLight,
    errorContainer = ErrorContainerLight,
)

val WarraqShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun WarraqTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    // Always render the Arabic studio chrome in RTL layout direction.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = WarraqShapes,
            content = content,
        )
    }
}
