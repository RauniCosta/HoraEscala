package br.com.pontosync.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Editorial Horology Palette — Warm Paper, Carbon Ink & Archival Semantic Accents (WCAG 2.1 AA >= 4.5:1)
val EmeraldCreditLight = Color(0xFF165B43)
val EmeraldCreditContainerLight = Color(0xFFE5F0EB)
val EmeraldCreditDark = Color(0xFF6EE7B7)
val EmeraldCreditContainerDark = Color(0xFF132E24)

val AmberDebitLight = Color(0xFFA13D22)
val AmberDebitContainerLight = Color(0xFFF8EAE5)
val AmberDebitDark = Color(0xFFF29B82)
val AmberDebitContainerDark = Color(0xFF351B14)

val SlateCompensatedLight = Color(0xFF1E4470)
val SlateCompensatedContainerLight = Color(0xFFE6EDF5)
val SlateCompensatedDark = Color(0xFF8CB8E8)
val SlateCompensatedContainerDark = Color(0xFF16263A)

val PurpleHolidayLight = Color(0xFF5B3A7A)
val PurpleHolidayContainerLight = Color(0xFFEFEAF4)
val PurpleHolidayDark = Color(0xFFC3A6E0)
val PurpleHolidayContainerDark = Color(0xFF271C33)

@Immutable
data class PontoSyncPalette(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val hairline: Color,
    val actionPrimary: Color,
    val onActionPrimary: Color,
    val credit: Color,
    val creditWash: Color,
    val debit: Color,
    val debitWash: Color,
    val scheduled: Color,
    val scheduledWash: Color,
    val holiday: Color,
    val holidayWash: Color
)

val LightPontoSyncPalette = PontoSyncPalette(
    isDark = false,
    canvas = Color(0xFFF6F4EF),
    surface = Color(0xFFFFFDF9),
    surfaceSubtle = Color(0xFFECE8DF),
    inkPrimary = Color(0xFF171614),
    inkSecondary = Color(0xFF5A564E),
    inkMuted = Color(0xFF827C72),
    hairline = Color(0xFFDFDAD0),
    actionPrimary = Color(0xFF171614),
    onActionPrimary = Color(0xFFFFFDF9),
    credit = EmeraldCreditLight,
    creditWash = EmeraldCreditContainerLight,
    debit = AmberDebitLight,
    debitWash = AmberDebitContainerLight,
    scheduled = SlateCompensatedLight,
    scheduledWash = SlateCompensatedContainerLight,
    holiday = PurpleHolidayLight,
    holidayWash = PurpleHolidayContainerLight
)

val DarkPontoSyncPalette = PontoSyncPalette(
    isDark = true,
    canvas = Color(0xFF121110),
    surface = Color(0xFF1C1B18),
    surfaceSubtle = Color(0xFF262420),
    inkPrimary = Color(0xFFF2EFE9),
    inkSecondary = Color(0xFFA8A297),
    inkMuted = Color(0xFF7D786E),
    hairline = Color(0xFF2E2C27),
    actionPrimary = Color(0xFFF2EFE9),
    onActionPrimary = Color(0xFF141311),
    credit = EmeraldCreditDark,
    creditWash = EmeraldCreditContainerDark,
    debit = AmberDebitDark,
    debitWash = AmberDebitContainerDark,
    scheduled = SlateCompensatedDark,
    scheduledWash = SlateCompensatedContainerDark,
    holiday = PurpleHolidayDark,
    holidayWash = PurpleHolidayContainerDark
)

val LocalPontoSyncPalette = staticCompositionLocalOf { LightPontoSyncPalette }

private val LightColors = lightColorScheme(
    primary = LightPontoSyncPalette.actionPrimary,
    onPrimary = LightPontoSyncPalette.onActionPrimary,
    primaryContainer = LightPontoSyncPalette.creditWash,
    onPrimaryContainer = LightPontoSyncPalette.credit,
    secondary = LightPontoSyncPalette.scheduled,
    onSecondary = Color.White,
    secondaryContainer = LightPontoSyncPalette.scheduledWash,
    onSecondaryContainer = LightPontoSyncPalette.scheduled,
    tertiary = LightPontoSyncPalette.debit,
    onTertiary = Color.White,
    tertiaryContainer = LightPontoSyncPalette.debitWash,
    onTertiaryContainer = LightPontoSyncPalette.debit,
    background = LightPontoSyncPalette.canvas,
    onBackground = LightPontoSyncPalette.inkPrimary,
    surface = LightPontoSyncPalette.surface,
    onSurface = LightPontoSyncPalette.inkPrimary,
    surfaceVariant = LightPontoSyncPalette.surfaceSubtle,
    onSurfaceVariant = LightPontoSyncPalette.inkSecondary,
    outline = LightPontoSyncPalette.inkMuted,
    outlineVariant = LightPontoSyncPalette.hairline,
    error = LightPontoSyncPalette.debit,
    onError = Color.White,
    errorContainer = LightPontoSyncPalette.debitWash,
    onErrorContainer = LightPontoSyncPalette.debit
)

private val DarkColors = darkColorScheme(
    primary = DarkPontoSyncPalette.actionPrimary,
    onPrimary = DarkPontoSyncPalette.onActionPrimary,
    primaryContainer = DarkPontoSyncPalette.creditWash,
    onPrimaryContainer = DarkPontoSyncPalette.credit,
    secondary = DarkPontoSyncPalette.scheduled,
    onSecondary = Color(0xFF0E1B2B),
    secondaryContainer = DarkPontoSyncPalette.scheduledWash,
    onSecondaryContainer = DarkPontoSyncPalette.scheduled,
    tertiary = DarkPontoSyncPalette.debit,
    onTertiary = Color(0xFF2B120B),
    tertiaryContainer = DarkPontoSyncPalette.debitWash,
    onTertiaryContainer = DarkPontoSyncPalette.debit,
    background = DarkPontoSyncPalette.canvas,
    onBackground = DarkPontoSyncPalette.inkPrimary,
    surface = DarkPontoSyncPalette.surface,
    onSurface = DarkPontoSyncPalette.inkPrimary,
    surfaceVariant = DarkPontoSyncPalette.surfaceSubtle,
    onSurfaceVariant = DarkPontoSyncPalette.inkSecondary,
    outline = DarkPontoSyncPalette.inkMuted,
    outlineVariant = DarkPontoSyncPalette.hairline,
    error = DarkPontoSyncPalette.debit,
    onError = Color(0xFF2B120B),
    errorContainer = DarkPontoSyncPalette.debitWash,
    onErrorContainer = DarkPontoSyncPalette.debit
)

val TabularNumberStyle = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontFeatureSettings = "tnum"
)

val TabularMonospaceStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum"
)

private val PontoSyncTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 52.sp,
        lineHeight = 56.sp,
        letterSpacing = (-1.8).sp,
        fontFeatureSettings = "tnum"
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 42.sp,
        lineHeight = 46.sp,
        letterSpacing = (-1.4).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp
    )
)

object PontoSyncThemeDefaults {
    val palette: PontoSyncPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalPontoSyncPalette.current
}

@Composable
fun PontoSyncTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkPontoSyncPalette else LightPontoSyncPalette
    val colors = if (darkTheme) DarkColors else LightColors

    CompositionLocalProvider(LocalPontoSyncPalette provides palette) {
        MaterialTheme(
            colorScheme = colors,
            typography = PontoSyncTypography,
            content = content
        )
    }
}
