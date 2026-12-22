package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.model.AppThemeMode

private val CreamColorScheme = lightColorScheme(
    primary = WarmBrownInk,
    onPrimary = CreamPaper,
    primaryContainer = CardLinen,
    onPrimaryContainer = DeepEspresso,
    secondary = WarmSandAccent,
    onSecondary = CreamPaper,
    secondaryContainer = Color(0xFFEDE3D6),
    onSecondaryContainer = WarmBrownInk,
    tertiary = MutedBrown,
    onTertiary = CreamPaper,
    background = CreamPaper,
    onBackground = WarmBrownInk,
    surface = CreamPaper,
    onSurface = WarmBrownInk,
    surfaceVariant = CardLinen,
    onSurfaceVariant = MutedBrown,
    outline = SoftBorder,
    outlineVariant = HairlineDivider,
    error = Color(0xFF8C3B30),
    onError = CreamPaper
)

private val KraftColorScheme = lightColorScheme(
    primary = DeepEspresso,
    onPrimary = CreamPaper,
    primaryContainer = KraftCard,
    onPrimaryContainer = DeepEspresso,
    secondary = Color(0xFF9F7E5E),
    onSecondary = CreamPaper,
    secondaryContainer = Color(0xFFE3D5C2),
    onSecondaryContainer = DeepEspresso,
    tertiary = MutedBrown,
    onTertiary = CreamPaper,
    background = KraftPaper,
    onBackground = DeepEspresso,
    surface = KraftPaper,
    onSurface = DeepEspresso,
    surfaceVariant = KraftCard,
    onSurfaceVariant = Color(0xFF6E584A),
    outline = KraftBorder,
    outlineVariant = Color(0xFFD8C6B2),
    error = Color(0xFF8C3B30),
    onError = CreamPaper
)

private val EveningColorScheme = darkColorScheme(
    primary = EveningInk,
    onPrimary = EveningPaper,
    primaryContainer = EveningCard,
    onPrimaryContainer = EveningInk,
    secondary = EveningAccent,
    onSecondary = EveningPaper,
    secondaryContainer = Color(0xFF473830),
    onSecondaryContainer = EveningInk,
    tertiary = EveningMuted,
    onTertiary = EveningPaper,
    background = EveningPaper,
    onBackground = EveningInk,
    surface = EveningPaper,
    onSurface = EveningInk,
    surfaceVariant = EveningCard,
    onSurfaceVariant = EveningMuted,
    outline = EveningBorder,
    outlineVariant = Color(0xFF463830),
    error = Color(0xFFD9887D),
    onError = EveningPaper
)

private val TicketShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun TicketMemoriesTheme(
    themeMode: AppThemeMode = AppThemeMode.PAPER_WARM,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeMode) {
        AppThemeMode.CREAM -> CreamColorScheme
        AppThemeMode.PAPER_WARM -> KraftColorScheme
        AppThemeMode.EVENING_SEPIA -> EveningColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TicketTypography,
        shapes = TicketShapes,
        content = content
    )
}
