package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Light Theme Palette — Emerald Ledger & Warm Paper
val EmeraldPrimary = Color(0xFF0C5F47)
val EmeraldOnPrimary = Color(0xFFFFFFFF)
val EmeraldPrimaryContainer = Color(0xFFD1FAE5)
val EmeraldOnPrimaryContainer = Color(0xFF022C22)

val AmberSecondary = Color(0xFFB45309)
val AmberOnSecondary = Color(0xFFFFFFFF)
val AmberSecondaryContainer = Color(0xFFFEF3C7)
val AmberOnSecondaryContainer = Color(0xFF451A03)

val SlateTertiary = Color(0xFF0369A1)
val SlateOnTertiary = Color(0xFFFFFFFF)
val SlateTertiaryContainer = Color(0xFFE0F2FE)
val SlateOnTertiaryContainer = Color(0xFF082F49)

val LightBackground = Color(0xFFF6F8F7)
val LightOnBackground = Color(0xFF0F172A)
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF0F172A)
val LightSurfaceVariant = Color(0xFFE9EFECE0).copy(alpha = 1f).let { Color(0xFFEAF0ED) }
val LightOnSurfaceVariant = Color(0xFF475569)
val LightOutline = Color(0xFFCBD5E1)
val LightOutlineVariant = Color(0xFFE2E8F0)

val ErrorLight = Color(0xFFDC2626)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF7F1D1D)

// Dark Theme Palette — Deep Pine & Mint Glow
val DarkPrimary = Color(0xFF5EEAD4)
val DarkOnPrimary = Color(0xFF042F2E)
val DarkPrimaryContainer = Color(0xFF0F4C3A)
val DarkOnPrimaryContainer = Color(0xFFCCFBF1)

val DarkSecondary = Color(0xFFFBBF24)
val DarkOnSecondary = Color(0xFF451A03)
val DarkSecondaryContainer = Color(0xFF78350F)
val DarkOnSecondaryContainer = Color(0xFFFEF3C7)

val DarkTertiary = Color(0xFF38BDF8)
val DarkOnTertiary = Color(0xFF082F49)
val DarkTertiaryContainer = Color(0xFF0C4A6E)
val DarkOnTertiaryContainer = Color(0xFFE0F2FE)

val DarkBackground = Color(0xFF0B1310)
val DarkOnBackground = Color(0xFFF1F5F9)
val DarkSurface = Color(0xFF131D19)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkSurfaceVariant = Color(0xFF1E2D27)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF334155)
val DarkOutlineVariant = Color(0xFF1E293B)

val ErrorDark = Color(0xFFFCA5A5)
val OnErrorDark = Color(0xFF7F1D1D)
val ErrorContainerDark = Color(0xFF7F1D1D)
val OnErrorContainerDark = Color(0xFFFEE2E2)

// Curated Category Colors
val CategoryColorPalette = listOf(
    0xFF0F766E, // Emerald
    0xFF0284C7, // Sky Blue
    0xFFD97706, // Amber
    0xFF7C3AED, // Violet
    0xFFEA580C, // Orange
    0xFF0891B2, // Cyan
    0xFFDB2777, // Rose
    0xFF16A34A, // Green
    0xFF4F46E5, // Indigo
    0xFF475569  // Slate
)
