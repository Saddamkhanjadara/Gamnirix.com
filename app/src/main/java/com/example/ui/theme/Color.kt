package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Primary AMOLED Dark Studio Palette (matches user specification)
val StudioBackground = Color(0xFF0B0D12)
val StudioSurface = Color(0xFF151923)
val StudioSurfaceElevated = Color(0xFF1C2230)
val StudioSurfaceHighlight = Color(0xFF252D40)
val StudioBorder = Color(0xFF2A3244)

val StudioPrimary = Color(0xFF7C4DFF)
val StudioPrimaryLight = Color(0xFF9E7BFF)
val StudioPrimaryContainer = Color(0xFF2D1E5F)
val StudioSecondary = Color(0xFF00D4FF)
val StudioSecondaryContainer = Color(0xFF0A3847)

val StudioTextPrimary = Color(0xFFFFFFFF)
val StudioTextSecondary = Color(0xFFA0AEC0)
val StudioTextMuted = Color(0xFF64748B)

// Semantic Status Colors
val StudioSuccess = Color(0xFF22C55E)
val StudioWarning = Color(0xFFF59E0B)
val StudioError = Color(0xFFEF4444)
val StudioInfo = Color(0xFF38BDF8)

// Light Theme Studio Palette (for optional Light mode in Settings)
val LightStudioBackground = Color(0xFFF4F6FB)
val LightStudioSurface = Color(0xFFFFFFFF)
val LightStudioSurfaceVariant = Color(0xFFE8EDF6)
val LightStudioTextPrimary = Color(0xFF0F172A)
val LightStudioTextSecondary = Color(0xFF475569)

// Code Editor Syntax Highlighting Palette (Dark)
object SyntaxColorsDark {
    val keyword = Color(0xFFC792EA)
    val typeOrWidget = Color(0xFF00D4FF)
    val stringLiteral = Color(0xFFA3E635)
    val numberLiteral = Color(0xFFFBBF24)
    val comment = Color(0xFF64748B)
    val annotation = Color(0xFFFF9E64)
    val operatorOrPunctuation = Color(0xFF94A3B8)
    val functionCall = Color(0xFF82AAFF)
    val xmlTag = Color(0xFF38BDF8)
    val xmlAttribute = Color(0xFF7C4DFF)
    val yamlKey = Color(0xFF00D4FF)
    val errorUnderline = Color(0xFFEF4444)
}

object SyntaxColorsLight {
    val keyword = Color(0xFF7C3AED)
    val typeOrWidget = Color(0xFF0284C7)
    val stringLiteral = Color(0xFF15803D)
    val numberLiteral = Color(0xFFD97706)
    val comment = Color(0xFF94A3B8)
    val annotation = Color(0xFFEA580C)
    val operatorOrPunctuation = Color(0xFF475569)
    val functionCall = Color(0xFF2563EB)
    val xmlTag = Color(0xFF0369A1)
    val xmlAttribute = Color(0xFF7C3AED)
    val yamlKey = Color(0xFF0284C7)
    val errorUnderline = Color(0xFFDC2626)
}
