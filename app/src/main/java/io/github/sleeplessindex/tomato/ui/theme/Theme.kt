package io.github.sleeplessindex.tomato.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object TomatoColors {
    val Background = Color(0xFF111318)
    val Surface = Color(0xFF1D2026)
    val SurfaceHigh = Color(0xFF262A33)
    val Divider = Color(0xFF2C3039)
    val TextMuted = Color(0xFFA9ADB8)
    val TextFaint = Color(0xFF8A8F9B)
    val SectionTitle = Color(0xFFE3E4EA)
    val Accent = Color(0xFF6D4AFF)
    val AccentSoft = Color(0xFFA995FF)
    val AccentContainer = Color(0xFF2A2354)
    val Danger = Color(0xFFFF8A8A)
    val DotInactive = Color(0xFF4A4F5B)
    val Banner = Color(0xFF2B2160)
    val BannerShapeA = Color(0xFF382D78)
    val BannerShapeB = Color(0xFF34296F)
}

data class TileTone(val container: Color, val content: Color)

object TileTones {
    val Folder = TileTone(Color(0xFF2A2354), Color(0xFFA995FF))
    val Image = TileTone(Color(0xFF10302C), Color(0xFF5FD9C0))
    val Video = TileTone(Color(0xFF3A2810), Color(0xFFF5B25F))
    val Audio = TileTone(Color(0xFF3B1F2E), Color(0xFFFF8FB3))
    val Document = TileTone(Color(0xFF14293F), Color(0xFF78B8FF))
    val Archive = TileTone(Color(0xFF33301A), Color(0xFFE3D36A))
    val Code = TileTone(Color(0xFF2C2F3A), Color(0xFFC4C7D2))
    val Other = TileTone(Color(0xFF2C2F3A), Color(0xFFC4C7D2))
    val Phone = TileTone(Color(0xFF2A2354), Color(0xFFA995FF))
    val Card = TileTone(Color(0xFF10302C), Color(0xFF5FD9C0))
}

private val TomatoScheme = darkColorScheme(
    primary = TomatoColors.Accent,
    onPrimary = Color.White,
    primaryContainer = TomatoColors.AccentContainer,
    onPrimaryContainer = TomatoColors.AccentSoft,
    secondary = TomatoColors.AccentSoft,
    background = TomatoColors.Background,
    onBackground = Color.White,
    surface = TomatoColors.Background,
    onSurface = Color.White,
    surfaceVariant = TomatoColors.Surface,
    onSurfaceVariant = TomatoColors.TextMuted,
    surfaceContainer = TomatoColors.Surface,
    surfaceContainerHigh = TomatoColors.SurfaceHigh,
    outline = TomatoColors.Divider,
    outlineVariant = TomatoColors.Divider,
    error = TomatoColors.Danger,
)

@Composable
fun TomatoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = TomatoScheme, content = content)
}
