package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// SCGP New Brand Identity Palette (Deep Navy, Sky Cyan, Orange-Red Gradient)
val ScgpRed = Color(0xFFE63946)
val ScgpRedDark = Color(0xFFC1121F)
val ScgpRedLight = Color(0xFFFEE2E2)

val ScgpBlue = Color(0xFF0077C8)
val ScgpBlueDark = Color(0xFF0B1F51)
val ScgpBlueLight = Color(0xFFE0F2FE)

val IndustrialSlate900 = Color(0xFF0B1F51)
val IndustrialSlate800 = Color(0xFF132D6B)
val IndustrialSlate700 = Color(0xFF1E3E85)
val IndustrialSlate600 = Color(0xFF475569)
val IndustrialSlate500 = Color(0xFF64748B)
val IndustrialSlate200 = Color(0xFFE2E8F0)
val IndustrialSlate100 = Color(0xFFF1F5F9)
val IndustrialSlate50 = Color(0xFFF8FAFC)

val ScgpAmber = Color(0xFFF77F00)
val ScgpAmberLight = Color(0xFFFEF3C7)
val ScgpAmberDark = Color(0xFFB45309)

val ScgpEmerald = Color(0xFF10B981)
val ScgpEmeraldLight = Color(0xFFD1FAE5)
val ScgpEmeraldDark = Color(0xFF047857)

val LineGreen = Color(0xFF06C755)

// Modern SCGP Brand Gradients & Accents
val CyanAccent = Color(0xFF00A3E0)
val VioletAccent = Color(0xFF7C3AED)
val OrangeFlame = Color(0xFFF77F00)

// Hero Banner Brush matching SCGP Blue-to-Cyan & subtle warm glow
val ElectricBlueBrush = Brush.horizontalGradient(
    colors = listOf(Color(0xFF0B1F51), Color(0xFF0066B3), Color(0xFF0095DA))
)

// Top App Bar Brush matching SCGP Deep Navy to Royal Blue
val ScgpHeaderBrush = Brush.horizontalGradient(
    colors = listOf(Color(0xFF08173E), Color(0xFF123175), Color(0xFF0B1F51))
)

// SCGP Orange-Red Action Brush (matching the 'P' in SCGP logo)
val ScgpLogoBrush = Brush.horizontalGradient(
    colors = listOf(Color(0xFFE63946), Color(0xFFF77F00))
)

val EmeraldGlowBrush = Brush.horizontalGradient(
    colors = listOf(Color(0xFF10B981), Color(0xFF059669))
)

val AmberFlameBrush = Brush.horizontalGradient(
    colors = listOf(Color(0xFFF77F00), Color(0xFFE63946))
)

val CardGlowBorder = Color(0x330077C8)
val CardSurfaceGlass = Color(0xFFFFFFFF)
