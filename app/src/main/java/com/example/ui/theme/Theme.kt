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
data class PersonaColors(
    val freudAccent: Color,
    val freudContainer: Color,
    val onFreudContainer: Color,
    val elenaAccent: Color,
    val elenaContainer: Color,
    val onElenaContainer: Color,
    val sealGreen: Color,
    val sealGreenContainer: Color,
    val subtleOutline: Color,
    val mutedText: Color
)

private val LightPersonaColors = PersonaColors(
    freudAccent = FreudPlum,
    freudContainer = FreudPlumContainer,
    onFreudContainer = FreudOnContainer,
    elenaAccent = ElenaTeal,
    elenaContainer = ElenaTealContainer,
    onElenaContainer = ElenaOnContainer,
    sealGreen = SealGreen,
    sealGreenContainer = SealGreenContainer,
    subtleOutline = SubtleOutline,
    mutedText = WarmMutedText
)

private val DarkPersonaColors = PersonaColors(
    freudAccent = DarkFreudPlum,
    freudContainer = DarkFreudContainer,
    onFreudContainer = Color(0xFFFADAE3),
    elenaAccent = DarkElenaTeal,
    elenaContainer = DarkElenaContainer,
    onElenaContainer = Color(0xFFCFF2EE),
    sealGreen = Color(0xFF81C7A2),
    sealGreenContainer = Color(0xFF1A3C2B),
    subtleOutline = EveningOutline,
    mutedText = DarkMutedText
)

val LocalPersonaColors = staticCompositionLocalOf { LightPersonaColors }

private val LightColorScheme = lightColorScheme(
    primary = SlateTealPrimary,
    onPrimary = Color.White,
    primaryContainer = SlateTealContainer,
    onPrimaryContainer = OnSlateTealContainer,
    secondary = SageSecondary,
    onSecondary = Color.White,
    secondaryContainer = SageContainer,
    onSecondaryContainer = OnSageContainer,
    tertiary = TerracottaTertiary,
    onTertiary = Color.White,
    tertiaryContainer = TerracottaContainer,
    onTertiaryContainer = OnTerracottaContainer,
    background = LinenBackground,
    onBackground = InkOnBackground,
    surface = AlabasterSurface,
    onSurface = InkOnBackground,
    surfaceVariant = ParchmentContainer,
    onSurfaceVariant = WarmMutedText,
    surfaceContainerLow = AlabasterSurface,
    surfaceContainer = ParchmentContainer,
    surfaceContainerHigh = ParchmentHighContainer,
    outline = WarmOutline,
    outlineVariant = SubtleOutline,
    error = ErrorCrimson,
    errorContainer = ErrorContainerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = Color(0xFFCDE7ED),
    secondary = DarkSecondary,
    onSecondary = Color(0xFF0E2C25),
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = Color(0xFFD2EFE6),
    tertiary = DarkTertiary,
    onTertiary = Color(0xFF3E1F0F),
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = Color(0xFFF9DCC9),
    background = EveningBackground,
    onBackground = DarkOnBackground,
    surface = EveningSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = EveningContainer,
    onSurfaceVariant = DarkMutedText,
    surfaceContainerLow = EveningSurface,
    surfaceContainer = EveningContainer,
    surfaceContainerHigh = EveningHighContainer,
    outline = EveningOutline,
    outlineVariant = Color(0xFF2D393D),
    error = Color(0xFFFFB4AB),
    errorContainer = Color(0xFF93000A)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SocraticaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val personaColors = if (darkTheme) DarkPersonaColors else LightPersonaColors

    CompositionLocalProvider(LocalPersonaColors provides personaColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
