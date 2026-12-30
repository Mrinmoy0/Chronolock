package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// 1. Obsidian — Executive Slate Navy (Dark) & Crisp Studio White (Light)
private fun studioColorScheme(): ColorScheme = darkColorScheme(
    primary = Color(0xFF3B7BFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF152A52),
    onPrimaryContainer = Color(0xFFC7DCFF),
    secondary = Color(0xFF10B981),
    onSecondary = Color(0xFF042219),
    secondaryContainer = Color(0xFF0C3128),
    onSecondaryContainer = Color(0xFFA7F3D0),
    tertiary = Color(0xFFF59E0B),
    onTertiary = Color(0xFF2B1A02),
    tertiaryContainer = Color(0xFF36260B),
    onTertiaryContainer = Color(0xFFFDE68A),
    error = Color(0xFFF43F5E),
    onError = Color.White,
    errorContainer = Color(0xFF3C1623),
    onErrorContainer = Color(0xFFFECDD3),
    background = CloudBackground,
    onBackground = CharcoalInk,
    surface = PureCardSurface,
    onSurface = CharcoalInk,
    surfaceVariant = SoftSandHigh,
    onSurfaceVariant = SoftSlateMuted,
    surfaceContainerLowest = Color(0xFF080E1B),
    surfaceContainerLow = SoftCreamLow,
    surfaceContainer = PureCardSurface,
    surfaceContainerHigh = SoftSandHigh,
    surfaceContainerHighest = SoftSandHighest,
    outline = SoftBorderLight,
    outlineVariant = Color(0xFF233355),
)

private fun studioLightColorScheme(): ColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FF),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4EA),
    onErrorContainer = Color(0xFF881337),
    background = Color(0xFFF4F7FC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE5EDF9),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEEF3FB),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE5EDF9),
    surfaceContainerHighest = Color(0xFFD7E3F5),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFD6E0EE),
)

// 2. Emerald — Deep Pine Charcoal (Dark) & Fresh Mint White (Light)
private fun forestColorScheme(): ColorScheme = darkColorScheme(
    primary = Color(0xFF10B981),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0C3328),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFF06B6D4),
    onSecondary = Color(0xFF04242B),
    secondaryContainer = Color(0xFF0B2F39),
    onSecondaryContainer = Color(0xFFA5F3FC),
    tertiary = Color(0xFFF59E0B),
    onTertiary = Color(0xFF2C1B02),
    tertiaryContainer = Color(0xFF34240B),
    onTertiaryContainer = Color(0xFFFDE68A),
    error = Color(0xFFFB7185),
    onError = Color(0xFF390B17),
    errorContainer = Color(0xFF3B1722),
    onErrorContainer = Color(0xFFFECDD3),
    background = Color(0xFF071613),
    onBackground = Color(0xFFECFBF6),
    surface = Color(0xFF0F241F),
    onSurface = Color(0xFFECFBF6),
    surfaceVariant = Color(0xFF16342D),
    onSurfaceVariant = Color(0xFF8EB8AA),
    surfaceContainerLowest = Color(0xFF05110E),
    surfaceContainerLow = Color(0xFF0B1C18),
    surfaceContainer = Color(0xFF0F241F),
    surfaceContainerHigh = Color(0xFF16342D),
    surfaceContainerHighest = Color(0xFF1F453B),
    outline = Color(0xFF254E43),
    outlineVariant = Color(0xFF1E4037),
)

private fun forestLightColorScheme(): ColorScheme = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFFAFE),
    onSecondaryContainer = Color(0xFF164E63),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4EA),
    onErrorContainer = Color(0xFF881337),
    background = Color(0xFFF1FBF6),
    onBackground = Color(0xFF0E241C),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0E241C),
    surfaceVariant = Color(0xFFDCF5E9),
    onSurfaceVariant = Color(0xFF3E6354),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFE7F7F0),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFDCF5E9),
    surfaceContainerHighest = Color(0xFFC9EBDC),
    outline = Color(0xFFBEE0D0),
    outlineVariant = Color(0xFFCCE7DB),
)

// 3. Bronze — Warm Espresso Slate (Dark) & Warm Ivory White (Light)
private fun paperColorScheme(): ColorScheme = darkColorScheme(
    primary = Color(0xFFE07A2F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3E2210),
    onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = Color(0xFF3B82F6),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF142B50),
    onSecondaryContainer = Color(0xFFBFDBFE),
    tertiary = Color(0xFFF59E0B),
    onTertiary = Color(0xFF2D1B02),
    tertiaryContainer = Color(0xFF39260A),
    onTertiaryContainer = Color(0xFFFDE68A),
    error = Color(0xFFF43F5E),
    onError = Color.White,
    errorContainer = Color(0xFF3D1622),
    onErrorContainer = Color(0xFFFECDD3),
    background = Color(0xFF14110F),
    onBackground = Color(0xFFFAF3EB),
    surface = Color(0xFF211C18),
    onSurface = Color(0xFFFAF3EB),
    surfaceVariant = Color(0xFF2D251F),
    onSurfaceVariant = Color(0xFFB8A696),
    surfaceContainerLowest = Color(0xFF0F0D0B),
    surfaceContainerLow = Color(0xFF1A1613),
    surfaceContainer = Color(0xFF211C18),
    surfaceContainerHigh = Color(0xFF2D251F),
    surfaceContainerHighest = Color(0xFF3B3128),
    outline = Color(0xFF473B30),
    outlineVariant = Color(0xFF392F27),
)

private fun paperLightColorScheme(): ColorScheme = lightColorScheme(
    primary = Color(0xFFC2590A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE5D0),
    onPrimaryContainer = Color(0xFF7C2D12),
    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFFBF7F2),
    onBackground = Color(0xFF261B12),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF261B12),
    surfaceVariant = Color(0xFFF4E7D9),
    onSurfaceVariant = Color(0xFF6B5342),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9F1E8),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF4E7D9),
    surfaceContainerHighest = Color(0xFFECDBCA),
    outline = Color(0xFFE5D2BF),
    outlineVariant = Color(0xFFECDDD0),
)

// 4. Aurora — Deep Indigo Plum (Dark) & Soft Lavender White (Light)
private fun duskColorScheme(): ColorScheme = darkColorScheme(
    primary = Color(0xFF8B5CF6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2B1C52),
    onPrimaryContainer = Color(0xFFDDD6FE),
    secondary = Color(0xFFEC4899),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF441634),
    onSecondaryContainer = Color(0xFFFBCFE8),
    tertiary = Color(0xFF22D3EE),
    onTertiary = Color(0xFF04252C),
    tertiaryContainer = Color(0xFF0E303D),
    onTertiaryContainer = Color(0xFFA5F3FC),
    error = Color(0xFFFB7185),
    onError = Color(0xFF3B0B17),
    errorContainer = Color(0xFF3F1624),
    onErrorContainer = Color(0xFFFECDD3),
    background = Color(0xFF100C1E),
    onBackground = Color(0xFFF5F1FF),
    surface = Color(0xFF1B1432),
    onSurface = Color(0xFFF5F1FF),
    surfaceVariant = Color(0xFF261D45),
    onSurfaceVariant = Color(0xFFB1A2D6),
    surfaceContainerLowest = Color(0xFF0B0816),
    surfaceContainerLow = Color(0xFF150F27),
    surfaceContainer = Color(0xFF1B1432),
    surfaceContainerHigh = Color(0xFF261D45),
    surfaceContainerHighest = Color(0xFF33275C),
    outline = Color(0xFF3F306E),
    outlineVariant = Color(0xFF322559),
)

private fun duskLightColorScheme(): ColorScheme = lightColorScheme(
    primary = Color(0xFF7C3AED),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF4C1D95),
    secondary = Color(0xFFDB2777),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE7F3),
    onSecondaryContainer = Color(0xFF831843),
    tertiary = Color(0xFF0891B2),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCFFAFE),
    onTertiaryContainer = Color(0xFF164E63),
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4EA),
    onErrorContainer = Color(0xFF881337),
    background = Color(0xFFF7F4FF),
    onBackground = Color(0xFF1D1333),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1D1333),
    surfaceVariant = Color(0xFFECE4FC),
    onSurfaceVariant = Color(0xFF5D4D7B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2EDFD),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFECE4FC),
    surfaceContainerHighest = Color(0xFFE0D5FA),
    outline = Color(0xFFD7C9F6),
    outlineVariant = Color(0xFFE3D9F8),
)

// 5. Midnight — Deep Ocean Navy (Dark) & Crisp Ice White (Light)
private fun midnightColorScheme(): ColorScheme = darkColorScheme(
    primary = Color(0xFF0EA5E9),
    onPrimary = Color.White,
    primaryContainer = IndigoSoftDark,
    onPrimaryContainer = OnIndigoSoftDark,
    secondary = FreshMintDark,
    onSecondary = Color(0xFF062B20),
    secondaryContainer = MintSoftDark,
    onSecondaryContainer = OnMintSoftDark,
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF332103),
    tertiaryContainer = HoneySoftDark,
    onTertiaryContainer = Color(0xFFFDE68A),
    error = Color(0xFFFB7185),
    onError = Color(0xFF3C0A17),
    errorContainer = CoralSoftDark,
    onErrorContainer = Color(0xFFFECDD3),
    background = ObsidianBackground,
    onBackground = ChalkInk,
    surface = GraphiteSurface,
    onSurface = ChalkInk,
    surfaceVariant = GraphiteSurfaceHigh,
    onSurfaceVariant = SteelMuted,
    surfaceContainerLowest = Color(0xFF040914),
    surfaceContainerLow = GraphiteSurfaceLow,
    surfaceContainer = GraphiteSurface,
    surfaceContainerHigh = GraphiteSurfaceHigh,
    surfaceContainerHighest = GraphiteSurfaceHighest,
    outline = HairlineDark,
    outlineVariant = Color(0xFF1E3052),
)

private fun midnightLightColorScheme(): ColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF2FF),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF059669),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1FAE5),
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = Color(0xFFD97706),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    error = Color(0xFFE11D48),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4EA),
    onErrorContainer = Color(0xFF881337),
    background = Color(0xFFF1F7FD),
    onBackground = Color(0xFF0C1A2B),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0C1A2B),
    surfaceVariant = Color(0xFFE2EEF9),
    onSurfaceVariant = Color(0xFF475E78),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEBF3FB),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE2EEF9),
    surfaceContainerHighest = Color(0xFFD3E4F5),
    outline = Color(0xFFC5D8EC),
    outlineVariant = Color(0xFFD5E4F3),
)

val ChronoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
private fun animateColorSchemeAsState(
    target: ColorScheme,
    durationMillis: Int = 650,
): ColorScheme {
    val spec = tween<Color>(durationMillis = durationMillis, easing = FastOutSlowInEasing)

    val primary by animateColorAsState(target.primary, spec, label = "theme_primary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "theme_on_primary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "theme_primary_container")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "theme_on_primary_container")
    val secondary by animateColorAsState(target.secondary, spec, label = "theme_secondary")
    val onSecondary by animateColorAsState(target.onSecondary, spec, label = "theme_on_secondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "theme_secondary_container")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, spec, label = "theme_on_secondary_container")
    val tertiary by animateColorAsState(target.tertiary, spec, label = "theme_tertiary")
    val onTertiary by animateColorAsState(target.onTertiary, spec, label = "theme_on_tertiary")
    val tertiaryContainer by animateColorAsState(target.tertiaryContainer, spec, label = "theme_tertiary_container")
    val onTertiaryContainer by animateColorAsState(target.onTertiaryContainer, spec, label = "theme_on_tertiary_container")
    val error by animateColorAsState(target.error, spec, label = "theme_error")
    val onError by animateColorAsState(target.onError, spec, label = "theme_on_error")
    val errorContainer by animateColorAsState(target.errorContainer, spec, label = "theme_error_container")
    val onErrorContainer by animateColorAsState(target.onErrorContainer, spec, label = "theme_on_error_container")
    val background by animateColorAsState(target.background, spec, label = "theme_background")
    val onBackground by animateColorAsState(target.onBackground, spec, label = "theme_on_background")
    val surface by animateColorAsState(target.surface, spec, label = "theme_surface")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "theme_on_surface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, spec, label = "theme_surface_variant")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, spec, label = "theme_on_surface_variant")
    val surfaceContainerLowest by animateColorAsState(target.surfaceContainerLowest, spec, label = "theme_container_lowest")
    val surfaceContainerLow by animateColorAsState(target.surfaceContainerLow, spec, label = "theme_container_low")
    val surfaceContainer by animateColorAsState(target.surfaceContainer, spec, label = "theme_container")
    val surfaceContainerHigh by animateColorAsState(target.surfaceContainerHigh, spec, label = "theme_container_high")
    val surfaceContainerHighest by animateColorAsState(target.surfaceContainerHighest, spec, label = "theme_container_highest")
    val outline by animateColorAsState(target.outline, spec, label = "theme_outline")
    val outlineVariant by animateColorAsState(target.outlineVariant, spec, label = "theme_outline_variant")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outline = outline,
        outlineVariant = outlineVariant,
    )
}

@Composable
fun ChronoLockTheme(
    template: DesignTemplate = DesignTemplate.STUDIO,
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val targetScheme = if (darkTheme) {
        when (template) {
            DesignTemplate.MIDNIGHT -> midnightColorScheme()
            DesignTemplate.FOREST -> forestColorScheme()
            DesignTemplate.PAPER -> paperColorScheme()
            DesignTemplate.DUSK -> duskColorScheme()
            DesignTemplate.STUDIO -> studioColorScheme()
        }
    } else {
        when (template) {
            DesignTemplate.MIDNIGHT -> midnightLightColorScheme()
            DesignTemplate.FOREST -> forestLightColorScheme()
            DesignTemplate.PAPER -> paperLightColorScheme()
            DesignTemplate.DUSK -> duskLightColorScheme()
            DesignTemplate.STUDIO -> studioLightColorScheme()
        }
    }
    val animatedScheme = animateColorSchemeAsState(target = targetScheme)

    MaterialTheme(
        colorScheme = animatedScheme,
        typography = ChronoTypography,
        shapes = ChronoShapes,
        content = content,
    )
}
