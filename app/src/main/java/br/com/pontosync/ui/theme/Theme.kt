package br.com.pontosync.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Paleta Semântica UI/UX Pro Max (WCAG 2.1 AA >= 4.5:1)
val EmeraldCreditLight = Color(0xFF0F766E)
val EmeraldCreditContainerLight = Color(0xFFCCFBF1)
val EmeraldCreditDark = Color(0xFF10B981)
val EmeraldCreditContainerDark = Color(0xFF064E3B)

val AmberDebitLight = Color(0xFFB45309)
val AmberDebitContainerLight = Color(0xFFFEF3C7)
val AmberDebitDark = Color(0xFFF59E0B)
val AmberDebitContainerDark = Color(0xFF78350F)

val SlateCompensatedLight = Color(0xFF1D4ED8)
val SlateCompensatedContainerLight = Color(0xFFDBEAFE)
val SlateCompensatedDark = Color(0xFF60A5FA)
val SlateCompensatedContainerDark = Color(0xFF1E3A8A)

val PurpleHolidayLight = Color(0xFF6D28D9)
val PurpleHolidayContainerLight = Color(0xFFEDE9FE)
val PurpleHolidayDark = Color(0xFFA78BFA)
val PurpleHolidayContainerDark = Color(0xFF4C1D95)

private val LightColors = lightColorScheme(
    primary = EmeraldCreditLight,
    onPrimary = Color.White,
    primaryContainer = EmeraldCreditContainerLight,
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = SlateCompensatedLight,
    onSecondary = Color.White,
    secondaryContainer = SlateCompensatedContainerLight,
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = AmberDebitLight,
    onTertiary = Color.White,
    tertiaryContainer = AmberDebitContainerLight,
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFF8FAFC),
    surface = Color.White,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF334155)
)

private val DarkColors = darkColorScheme(
    primary = EmeraldCreditDark,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = EmeraldCreditContainerDark,
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = SlateCompensatedDark,
    secondaryContainer = SlateCompensatedContainerDark,
    onSecondaryContainer = Color(0xFFDBEAFE),
    tertiary = AmberDebitDark,
    tertiaryContainer = AmberDebitContainerDark,
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF0F172A),
    surface = Color(0xFF1E293B),
    surfaceVariant = Color(0xFF334155),
    onSurfaceVariant = Color(0xFFCBD5E1)
)

val TabularMonospaceStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum"
)

private val PontoSyncTypography = Typography(
    displayMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 38.sp,
        lineHeight = 44.sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    )
)

@Composable
fun PontoSyncTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colors,
        typography = PontoSyncTypography,
        content = content
    )
}
