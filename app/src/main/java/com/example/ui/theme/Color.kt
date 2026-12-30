package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Default Executive Slate Navy Palette ("Obsidian" — replaces harsh white)
val CloudBackground = Color(0xFF0A101F)
val PureCardSurface = Color(0xFF131D33)
val SoftCreamLow = Color(0xFF0F182B)
val SoftSandHigh = Color(0xFF1B2742)
val SoftSandHighest = Color(0xFF243456)
val SoftBorderLight = Color(0xFF2A3B60)
val CharcoalInk = Color(0xFFF1F5FF)
val SoftSlateMuted = Color(0xFF9EB0D0)

// Vibrant Midnight Navy Dark Palette
val ObsidianBackground = Color(0xFF060C18)
val GraphiteSurface = Color(0xFF0E182D)
val GraphiteSurfaceLow = Color(0xFF0A1224)
val GraphiteSurfaceHigh = Color(0xFF162440)
val GraphiteSurfaceHighest = Color(0xFF1F3256)
val HairlineDark = Color(0xFF263A61)
val ChalkInk = Color(0xFFF3F7FF)
val SteelMuted = Color(0xFF99AED0)

// Signature Accents — Crisp Executive Sapphire Blue
val CalmIndigo = Color(0xFF3B7BFF)
val CalmIndigoDark = Color(0xFF38BDF8)
val IndigoSoftLight = Color(0xFF152A52)
val IndigoSoftDark = Color(0xFF102A49)
val OnIndigoSoftDark = Color(0xFFBAE6FD)

// Luminous Emerald Mint (Break / Complete / Shield)
val FreshMint = Color(0xFF10B981)
val FreshMintDark = Color(0xFF34D399)
val MintSoftLight = Color(0xFF0C3128)
val MintSoftDark = Color(0xFF0B2F27)
val OnMintSoftDark = Color(0xFFA7F3D0)

// Champagne Marigold Amber (Streak / Trophy / Energy)
val HoneyAmber = Color(0xFFF59E0B)
val HoneySoftLight = Color(0xFF36260B)
val HoneySoftDark = Color(0xFF38250A)

// Crisp Coral Rose (Ended early / Fine / Lock alert)
val SoftCoral = Color(0xFFF43F5E)
val CoralSoftLight = Color(0xFF3C1623)
val CoralSoftDark = Color(0xFF3F1624)

// Vivid Harmonious Subject / Avatar Swatches
val SubjectSky = Color(0xFF3B82F6)       // Sapphire Blue
val SubjectMint = Color(0xFF10B981)      // Emerald Mint
val SubjectHoney = Color(0xFFF59E0B)     // Champagne Amber
val SubjectTeal = Color(0xFF8B5CF6)      // Royal Violet
val SubjectLavender = Color(0xFFEC4899)  // Rose Berry
val SubjectPeach = Color(0xFF06B6D4)     // Lagoon Cyan

val SubjectSwatches = listOf(
    SubjectSky,
    SubjectMint,
    SubjectHoney,
    SubjectTeal,
    SubjectLavender,
    SubjectPeach,
)

fun subjectColorFromIndex(index: Int): Color {
    return SubjectSwatches[Math.floorMod(index, SubjectSwatches.size)]
}
