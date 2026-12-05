package com.example.offlinecardvault.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val VaultDarkColorScheme = darkColorScheme(
    primary = BlueAccent,
    onPrimary = TextPrimary,
    primaryContainer = BlueSubtleContainer,
    onPrimaryContainer = BlueAccentSoft,
    secondary = BlueAccentSoft,
    onSecondary = NavyDeep,
    secondaryContainer = CharcoalElevated,
    onSecondaryContainer = TextPrimary,
    background = NavyDeep,
    onBackground = TextPrimary,
    surface = NavySurface,
    onSurface = TextPrimary,
    surfaceVariant = CharcoalCard,
    onSurfaceVariant = TextSecondary,
    outline = CharcoalBorder,
    error = RoseError,
    onError = NavyDeep,
    errorContainer = RoseContainer,
    onErrorContainer = RoseError
)

@Composable
fun OfflineCardVaultTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VaultDarkColorScheme,
        typography = VaultTypography,
        content = content
    )
}
