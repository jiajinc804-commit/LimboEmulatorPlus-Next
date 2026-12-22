package com.limbo.emu.plus.next.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.limbo.emu.plus.next.core.data.settings.ThemeMode

private val CyanPrimary = Color(0xFF00C2D1)
private val CyanOnPrimary = Color(0xFF00363C)
private val CyanContainerDark = Color(0xFF004F58)
private val CyanContainerLight = Color(0xFFC5F4F8)
private val SlateSecondary = Color(0xFF8AA8BE)
private val AmberTertiary = Color(0xFFFFB74D)

private val DarkColors = darkColorScheme(
    primary = CyanPrimary,
    onPrimary = CyanOnPrimary,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = Color(0xFF9DF0F8),
    secondary = SlateSecondary,
    onSecondary = Color(0xFF102433),
    secondaryContainer = Color(0xFF203242),
    onSecondaryContainer = Color(0xFFCDE3F5),
    tertiary = AmberTertiary,
    onTertiary = Color(0xFF422700),
    background = Color(0xFF0B111A),
    onBackground = Color(0xFFE4ECF5),
    surface = Color(0xFF111926),
    onSurface = Color(0xFFE4ECF5),
    surfaceVariant = Color(0xFF1A2535),
    onSurfaceVariant = Color(0xFFA7B8CC),
    outline = Color(0xFF334459),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF006A73),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = Color(0xFF002024),
    secondary = Color(0xFF3D5C72),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6E6F2),
    onSecondaryContainer = Color(0xFF132634),
    tertiary = Color(0xFF9C5B00),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF4F7FB),
    onBackground = Color(0xFF111824),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111824),
    surfaceVariant = Color(0xFFE6EEF5),
    onSurfaceVariant = Color(0xFF435365),
    outline = Color(0xFFC1D0DF),
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

@Composable
fun LimboNextTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    useDynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content,
    )
}
