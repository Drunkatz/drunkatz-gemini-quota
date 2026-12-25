package com.catnip.quota.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.catnip.quota.model.QuotaHealth

object CatnipColors {
    val BgDeep = Color(0xFF090E1A)
    val BgCard = Color(0xFF131C30)
    val BgCardElevated = Color(0xFF1B2742)
    val BgGlassOverlay = Color(0xEE0D1424)
    val BorderSubtle = Color(0xFF28385C)

    val CatnipMint = Color(0xFF34F5B5)
    val CatnipCyan = Color(0xFF22D3EE)
    val CatnipViolet = Color(0xFFA78BFA)
    val WarningAmber = Color(0xFFFFB84D)
    val DangerCoral = Color(0xFFFF5E7E)
    val LockedSlate = Color(0xFF64748B)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
}

fun healthColor(health: QuotaHealth): Color = when (health) {
    QuotaHealth.ABUNDANT -> CatnipColors.CatnipMint
    QuotaHealth.MODERATE -> CatnipColors.WarningAmber
    QuotaHealth.LOW -> Color(0xFFFF8A4C)
    QuotaHealth.DEPLETED -> CatnipColors.DangerCoral
    QuotaHealth.LOCKED -> CatnipColors.LockedSlate
}

fun ratioColor(ratio: Float): Color = when {
    ratio >= 0.65f -> CatnipColors.CatnipMint
    ratio >= 0.30f -> CatnipColors.WarningAmber
    ratio > 0.05f -> Color(0xFFFF8A4C)
    else -> CatnipColors.DangerCoral
}

private val CatnipDarkColorScheme = darkColorScheme(
    primary = CatnipColors.CatnipMint,
    onPrimary = Color(0xFF042219),
    secondary = CatnipColors.CatnipViolet,
    onSecondary = Color(0xFF140B29),
    tertiary = CatnipColors.CatnipCyan,
    background = CatnipColors.BgDeep,
    onBackground = CatnipColors.TextPrimary,
    surface = CatnipColors.BgCard,
    onSurface = CatnipColors.TextPrimary,
    surfaceVariant = CatnipColors.BgCardElevated,
    onSurfaceVariant = CatnipColors.TextSecondary,
    error = CatnipColors.DangerCoral
)

@Composable
fun CatnipQuotaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CatnipDarkColorScheme,
        content = content
    )
}
