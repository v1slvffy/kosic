package com.kosic.app.frontend.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.kosic.app.backend.model.AppPalette

private val OceanLight = lightColorScheme(
    primary = Color(0xFF1F5B8E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5E6FA),
    onPrimaryContainer = Color(0xFF0A243D),
    secondary = Color(0xFF4C6075),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE7F2),
    onSecondaryContainer = Color(0xFF122130),
    tertiary = Color(0xFF5F5178),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE9DFF8),
    onTertiaryContainer = Color(0xFF211834),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7F9FC),
    onBackground = Color(0xFF101B27),
    surface = Color(0xFFF7F9FC),
    onSurface = Color(0xFF101B27),
    surfaceVariant = Color(0xFFE0E7F0),
    onSurfaceVariant = Color(0xFF526273),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F5FA),
    surfaceContainer = Color(0xFFEAEFF6),
    surfaceContainerHigh = Color(0xFFE2E9F2),
    surfaceContainerHighest = Color(0xFFD9E2EC),
    outline = Color(0xFF717E8C),
    outlineVariant = Color(0xFFD8E1EB),
)

private val OceanDark = darkColorScheme(
    primary = Color(0xFF9AC5F4),
    onPrimary = Color(0xFF0B2F52),
    primaryContainer = Color(0xFF17456E),
    onPrimaryContainer = Color(0xFFD5E6FA),
    secondary = Color(0xFFB5C7DB),
    onSecondary = Color(0xFF203245),
    secondaryContainer = Color(0xFF35485C),
    onSecondaryContainer = Color(0xFFDCE7F2),
    tertiary = Color(0xFFCDBCE8),
    onTertiary = Color(0xFF34274A),
    tertiaryContainer = Color(0xFF4B3D62),
    onTertiaryContainer = Color(0xFFE9DFF8),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0D141F),
    onBackground = Color(0xFFECF2FA),
    surface = Color(0xFF0D141F),
    onSurface = Color(0xFFECF2FA),
    surfaceVariant = Color(0xFF223044),
    onSurfaceVariant = Color(0xFF93A3B8),
    surfaceContainerLowest = Color(0xFF080D15),
    surfaceContainerLow = Color(0xFF121B29),
    surfaceContainer = Color(0xFF172334),
    surfaceContainerHigh = Color(0xFF1F2D42),
    surfaceContainerHighest = Color(0xFF28384F),
    outline = Color(0xFF46576E),
    outlineVariant = Color(0xFF253449),
)

private val TerracottaLight = lightColorScheme(
    primary = Color(0xFF8F4A38),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFADBD1),
    onPrimaryContainer = Color(0xFF391208),
    secondary = Color(0xFF725850),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF5DFD8),
    onSecondaryContainer = Color(0xFF2B1812),
    tertiary = Color(0xFF6A5E3B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF0E3B9),
    onTertiaryContainer = Color(0xFF231C06),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFCF8F6),
    onBackground = Color(0xFF221A17),
    surface = Color(0xFFFCF8F6),
    onSurface = Color(0xFF221A17),
    surfaceVariant = Color(0xFFF0E1DC),
    onSurfaceVariant = Color(0xFF63534D),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F0ED),
    surfaceContainer = Color(0xFFF1E8E4),
    surfaceContainerHigh = Color(0xFFEBE0DB),
    surfaceContainerHighest = Color(0xFFE3D6D0),
    outline = Color(0xFF84736C),
    outlineVariant = Color(0xFFE3D3CC),
)

private val TerracottaDark = darkColorScheme(
    primary = Color(0xFFF3B8A6),
    onPrimary = Color(0xFF531E11),
    primaryContainer = Color(0xFF703323),
    onPrimaryContainer = Color(0xFFFADBD1),
    secondary = Color(0xFFE0BFB5),
    onSecondary = Color(0xFF412B24),
    secondaryContainer = Color(0xFF594139),
    onSecondaryContainer = Color(0xFFF5DFD8),
    tertiary = Color(0xFFD5C69C),
    onTertiary = Color(0xFF393012),
    tertiaryContainer = Color(0xFF514626),
    onTertiaryContainer = Color(0xFFF0E3B9),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF171210),
    onBackground = Color(0xFFF3E9E5),
    surface = Color(0xFF171210),
    onSurface = Color(0xFFF3E9E5),
    surfaceVariant = Color(0xFF382C28),
    onSurfaceVariant = Color(0xFFB5A19A),
    surfaceContainerLowest = Color(0xFF100C0B),
    surfaceContainerLow = Color(0xFF1F1917),
    surfaceContainer = Color(0xFF261F1C),
    surfaceContainerHigh = Color(0xFF302724),
    surfaceContainerHighest = Color(0xFF3B312D),
    outline = Color(0xFF6D5B55),
    outlineVariant = Color(0xFF3C2F2A),
)

private val SageLight = lightColorScheme(
    primary = Color(0xFF3E6851),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCFEAD9),
    onPrimaryContainer = Color(0xFF0E291B),
    secondary = Color(0xFF516358),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD7E6DC),
    onSecondaryContainer = Color(0xFF14231A),
    tertiary = Color(0xFF476273),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD0E6F5),
    onTertiaryContainer = Color(0xFF0E222E),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF6FAF7),
    onBackground = Color(0xFF161E19),
    surface = Color(0xFFF6FAF7),
    onSurface = Color(0xFF161E19),
    surfaceVariant = Color(0xFFDEE7E1),
    onSurfaceVariant = Color(0xFF516056),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF5F0),
    surfaceContainer = Color(0xFFE8EFEA),
    surfaceContainerHigh = Color(0xFFE0E9E3),
    surfaceContainerHighest = Color(0xFFD7E2DB),
    outline = Color(0xFF707E74),
    outlineVariant = Color(0xFFD3DFD7),
)

private val SageDark = darkColorScheme(
    primary = Color(0xFFA7D3B8),
    onPrimary = Color(0xFF133925),
    primaryContainer = Color(0xFF27503A),
    onPrimaryContainer = Color(0xFFCFEAD9),
    secondary = Color(0xFFB8CBBF),
    onSecondary = Color(0xFF24352B),
    secondaryContainer = Color(0xFF394B40),
    onSecondaryContainer = Color(0xFFD7E6DC),
    tertiary = Color(0xFFAFCBE0),
    onTertiary = Color(0xFF183444),
    tertiaryContainer = Color(0xFF2F4A5B),
    onTertiaryContainer = Color(0xFFD0E6F5),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF101613),
    onBackground = Color(0xFFE9F0EB),
    surface = Color(0xFF101613),
    onSurface = Color(0xFFE9F0EB),
    surfaceVariant = Color(0xFF28352D),
    onSurfaceVariant = Color(0xFF99ABA0),
    surfaceContainerLowest = Color(0xFF0A0F0D),
    surfaceContainerLow = Color(0xFF161E19),
    surfaceContainer = Color(0xFF1C2620),
    surfaceContainerHigh = Color(0xFF243029),
    surfaceContainerHighest = Color(0xFF2D3B32),
    outline = Color(0xFF54665B),
    outlineVariant = Color(0xFF2B3830),
)

fun kosicColorScheme(palette: AppPalette, dark: Boolean): ColorScheme = when (palette) {
    AppPalette.OCEAN -> if (dark) OceanDark else OceanLight
    AppPalette.TERRACOTTA -> if (dark) TerracottaDark else TerracottaLight
    AppPalette.SAGE -> if (dark) SageDark else SageLight
}

fun adaptivePlayerColorScheme(
    base: ColorScheme,
    seed: Color?,
    dark: Boolean,
): ColorScheme {
    if (seed == null) return base
    val neutral = if (dark) Color(0xFF101318) else Color(0xFFFBF9F7)
    val surfaceTint = lerp(neutral, seed, if (dark) 0.16f else 0.08f)
    val containerLow = lerp(neutral, seed, if (dark) 0.22f else 0.13f)
    val containerMid = lerp(neutral, seed, if (dark) 0.28f else 0.18f)
    val containerHigh = lerp(neutral, seed, if (dark) 0.34f else 0.24f)
    val primary = if (dark) {
        lerp(seed, Color(0xFFF2F4F8), 0.56f)
    } else {
        lerp(seed, Color(0xFF14171D), 0.36f)
    }
    val onPrimary = if (dark) Color(0xFF12161D) else Color(0xFFFFFFFF)
    val primaryContainer = if (dark) {
        lerp(seed, Color(0xFF14181F), 0.44f)
    } else {
        lerp(seed, Color(0xFFFFFFFF), 0.72f)
    }
    val onPrimaryContainer = if (dark) Color(0xFFF3F5F8) else Color(0xFF181C22)

    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondaryContainer = containerHigh,
        onSecondaryContainer = base.onSurface,
        background = surfaceTint,
        surface = surfaceTint,
        surfaceContainerLow = containerLow,
        surfaceContainer = containerMid,
        surfaceContainerHigh = containerHigh,
        surfaceContainerHighest = lerp(containerHigh, seed, 0.12f),
    )
}
