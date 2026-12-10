package com.example.noir.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.noir.core.datastore.NoirSettingsState
import com.example.noir.core.model.AccentPreset
import com.example.noir.core.model.ThemeMode

val SpaceGroteskFontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold)
)

val PlusJakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

data class NoirGlassTokens(
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val glassSurface: Color,
    val glassElevated: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val glassIntensity: Float,
    val blurEnabled: Boolean,
    val reducedMotion: Boolean,
    val highContrast: Boolean
)

val LocalNoirGlass = staticCompositionLocalOf {
    NoirGlassTokens(
        isDark = true,
        backgroundTop = Color(0xFF06080D),
        backgroundBottom = Color(0xFF0C111D),
        glassSurface = Color(0xAA121826),
        glassElevated = Color(0xCC1A2236),
        glassBorder = Color(0x3894E2FF),
        glassHighlight = Color(0x22FFFFFF),
        accentPrimary = Color(0xFF5CE1E6),
        accentSecondary = Color(0xFF9B7BFF),
        textPrimary = Color(0xFFF3F6FC),
        textSecondary = Color(0xFF9BA8C2),
        glassIntensity = 0.78f,
        blurEnabled = true,
        reducedMotion = false,
        highContrast = false
    )
}

private fun accentPairFor(preset: AccentPreset): Pair<Color, Color> = when (preset) {
    AccentPreset.OBSIDIAN_CYAN -> Color(0xFF5CE1E6) to Color(0xFF9B7BFF)
    AccentPreset.AMETHYST_GLASS -> Color(0xFFC084FC) to Color(0xFF38BDF8)
    AccentPreset.EMERALD_NOIR -> Color(0xFF34D399) to Color(0xFF22D3EE)
    AccentPreset.CRIMSON_VELVET -> Color(0xFFFB7185) to Color(0xFFF59E0B)
    AccentPreset.AURORA_GOLD -> Color(0xFFFBBF24) to Color(0xFF5CE1E6)
}

@Composable
fun NoirTheme(
    settings: NoirSettingsState,
    dynamicArtworkAccent: Color? = null,
    content: @Composable () -> Unit
) {
    val isDark = when (settings.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val (basePrimary, baseSecondary) = accentPairFor(settings.accentPreset)
    val primary = dynamicArtworkAccent ?: basePrimary
    val secondary = baseSecondary
    val alphaFactor = settings.glassTransparency.coerceIn(0.3f, 0.96f)

    val tokens = if (isDark) {
        NoirGlassTokens(
            isDark = true,
            backgroundTop = if (settings.highContrast) Color(0xFF000000) else Color(0xFF06080D),
            backgroundBottom = if (settings.highContrast) Color(0xFF07090F) else Color(0xFF0D1322),
            glassSurface = Color(0xFF121826).copy(alpha = alphaFactor * 0.85f),
            glassElevated = Color(0xFF192235).copy(alpha = (alphaFactor + 0.1f).coerceAtMost(0.95f)),
            glassBorder = if (settings.highContrast) primary.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.14f + settings.glassIntensity * 0.12f),
            glassHighlight = Color.White.copy(alpha = 0.08f + settings.glassIntensity * 0.08f),
            accentPrimary = primary,
            accentSecondary = secondary,
            textPrimary = Color(0xFFF5F8FF),
            textSecondary = if (settings.highContrast) Color(0xFFD2DCF0) else Color(0xFF9BA8C2),
            glassIntensity = settings.glassIntensity,
            blurEnabled = settings.blurEnabled,
            reducedMotion = settings.reducedMotion,
            highContrast = settings.highContrast
        )
    } else {
        NoirGlassTokens(
            isDark = false,
            backgroundTop = Color(0xFFF2F5FA),
            backgroundBottom = Color(0xFFE5ECF6),
            glassSurface = Color(0xFFFFFFFF).copy(alpha = alphaFactor * 0.86f),
            glassElevated = Color(0xFFFFFFFF).copy(alpha = 0.94f),
            glassBorder = if (settings.highContrast) Color(0xFF111827).copy(alpha = 0.55f) else Color(0xFF0F172A).copy(alpha = 0.10f),
            glassHighlight = Color.White.copy(alpha = 0.55f),
            accentPrimary = primary.copy(alpha = 1f),
            accentSecondary = secondary,
            textPrimary = Color(0xFF0E1420),
            textSecondary = if (settings.highContrast) Color(0xFF1E293B) else Color(0xFF4B5870),
            glassIntensity = settings.glassIntensity,
            blurEnabled = settings.blurEnabled,
            reducedMotion = settings.reducedMotion,
            highContrast = settings.highContrast
        )
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = tokens.accentPrimary,
            onPrimary = Color(0xFF061018),
            secondary = tokens.accentSecondary,
            onSecondary = Color(0xFF061018),
            tertiary = Color(0xFF34D399),
            background = tokens.backgroundTop,
            onBackground = tokens.textPrimary,
            surface = tokens.glassSurface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.glassElevated,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.glassBorder,
            error = Color(0xFFFB7185)
        )
    } else {
        lightColorScheme(
            primary = tokens.accentPrimary,
            onPrimary = Color.White,
            secondary = tokens.accentSecondary,
            onSecondary = Color.White,
            tertiary = Color(0xFF059669),
            background = tokens.backgroundTop,
            onBackground = tokens.textPrimary,
            surface = tokens.glassSurface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.glassElevated,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.glassBorder,
            error = Color(0xFFE11D48)
        )
    }

    val scale = settings.fontScaleMultiplier.coerceIn(0.85f, 1.35f)
    val typography = Typography(
        displaySmall = TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (28f * scale).sp,
            lineHeight = (34f * scale).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (22f * scale).sp,
            lineHeight = (28f * scale).sp
        ),
        titleLarge = TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (18f * scale).sp,
            lineHeight = (24f * scale).sp
        ),
        titleMedium = TextStyle(
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15f * scale).sp,
            lineHeight = (21f * scale).sp
        ),
        bodyLarge = TextStyle(
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * scale).sp,
            lineHeight = (22f * scale).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13f * scale).sp,
            lineHeight = (19f * scale).sp
        ),
        labelMedium = TextStyle(
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * scale).sp,
            lineHeight = (15f * scale).sp
        ),
        labelSmall = TextStyle(
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (10.5f * scale).sp,
            lineHeight = (14f * scale).sp
        )
    )

    val shapes = Shapes(
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(20.dp),
        large = RoundedCornerShape(28.dp)
    )

    CompositionLocalProvider(LocalNoirGlass provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
