package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class DesignTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val isDark: Boolean,
    val previewBackground: Color,
    val previewCard: Color,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewTertiary: Color,
    val lightPreviewBackground: Color,
    val lightPreviewCard: Color,
    val lightPreviewPrimary: Color,
    val lightPreviewSecondary: Color,
    val lightPreviewTertiary: Color,
) {
    STUDIO(
        id = "studio",
        title = "Obsidian",
        subtitle = "Executive slate, sapphire & teal",
        isDark = true,
        previewBackground = Color(0xFF0A101F),
        previewCard = Color(0xFF131D33),
        previewPrimary = Color(0xFF3B7BFF),
        previewSecondary = Color(0xFF10B981),
        previewTertiary = Color(0xFFF59E0B),
        lightPreviewBackground = Color(0xFFF4F7FC),
        lightPreviewCard = Color(0xFFFFFFFF),
        lightPreviewPrimary = Color(0xFF2563EB),
        lightPreviewSecondary = Color(0xFF059669),
        lightPreviewTertiary = Color(0xFFD97706),
    ),
    FOREST(
        id = "forest",
        title = "Emerald",
        subtitle = "Deep pine charcoal, jade & cyan",
        isDark = true,
        previewBackground = Color(0xFF071613),
        previewCard = Color(0xFF0F241F),
        previewPrimary = Color(0xFF10B981),
        previewSecondary = Color(0xFF06B6D4),
        previewTertiary = Color(0xFFF59E0B),
        lightPreviewBackground = Color(0xFFF1FBF6),
        lightPreviewCard = Color(0xFFFFFFFF),
        lightPreviewPrimary = Color(0xFF059669),
        lightPreviewSecondary = Color(0xFF0891B2),
        lightPreviewTertiary = Color(0xFFD97706),
    ),
    PAPER(
        id = "paper",
        title = "Bronze",
        subtitle = "Warm espresso slate, copper & cobalt",
        isDark = true,
        previewBackground = Color(0xFF14110F),
        previewCard = Color(0xFF211C18),
        previewPrimary = Color(0xFFE07A2F),
        previewSecondary = Color(0xFF3B82F6),
        previewTertiary = Color(0xFFF59E0B),
        lightPreviewBackground = Color(0xFFFBF7F2),
        lightPreviewCard = Color(0xFFFFFFFF),
        lightPreviewPrimary = Color(0xFFC2590A),
        lightPreviewSecondary = Color(0xFF2563EB),
        lightPreviewTertiary = Color(0xFFD97706),
    ),
    DUSK(
        id = "dusk",
        title = "Aurora",
        subtitle = "Royal indigo, violet & rose glow",
        isDark = true,
        previewBackground = Color(0xFF100C1E),
        previewCard = Color(0xFF1B1432),
        previewPrimary = Color(0xFF8B5CF6),
        previewSecondary = Color(0xFFEC4899),
        previewTertiary = Color(0xFF22D3EE),
        lightPreviewBackground = Color(0xFFF7F4FF),
        lightPreviewCard = Color(0xFFFFFFFF),
        lightPreviewPrimary = Color(0xFF7C3AED),
        lightPreviewSecondary = Color(0xFFDB2777),
        lightPreviewTertiary = Color(0xFF0891B2),
    ),
    MIDNIGHT(
        id = "midnight",
        title = "Midnight",
        subtitle = "Deep ocean navy, ice cyan & gold",
        isDark = true,
        previewBackground = Color(0xFF060C18),
        previewCard = Color(0xFF0E182D),
        previewPrimary = Color(0xFF0EA5E9),
        previewSecondary = Color(0xFF34D399),
        previewTertiary = Color(0xFFFBBF24),
        lightPreviewBackground = Color(0xFFF1F7FD),
        lightPreviewCard = Color(0xFFFFFFFF),
        lightPreviewPrimary = Color(0xFF0284C7),
        lightPreviewSecondary = Color(0xFF059669),
        lightPreviewTertiary = Color(0xFFD97706),
    );

    fun bgFor(dark: Boolean): Color = if (dark) previewBackground else lightPreviewBackground
    fun cardFor(dark: Boolean): Color = if (dark) previewCard else lightPreviewCard
    fun primaryFor(dark: Boolean): Color = if (dark) previewPrimary else lightPreviewPrimary
    fun secondaryFor(dark: Boolean): Color = if (dark) previewSecondary else lightPreviewSecondary
    fun tertiaryFor(dark: Boolean): Color = if (dark) previewTertiary else lightPreviewTertiary

    companion object {
        fun fromId(id: String?): DesignTemplate {
            return entries.firstOrNull { it.id == id } ?: STUDIO
        }
    }
}
