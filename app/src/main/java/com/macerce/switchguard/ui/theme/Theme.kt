package com.macerce.switchguard.ui.theme

import android.app.Activity
import android.content.pm.PackageManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.core.view.WindowCompat
import com.macerce.switchguard.R

// SwitchGuard Next — Obsidian Telemetry (Dark) & Porcelain Frost (Light).
// Dinamik duvar kâğıdı renkleri kullanılmaz; endüstriyel telemetri kontrastı her cihazda sabittir.

private val Light = lightColorScheme(
    primary = Color(0xFF007F73),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC4F5EA),
    onPrimaryContainer = Color(0xFF00241F),
    secondary = Color(0xFF0066CC),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6E9FF),
    onSecondaryContainer = Color(0xFF001E42),
    tertiary = Color(0xFF5B4CE6),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE4E0FF),
    onTertiaryContainer = Color(0xFF160B52),
    error = Color(0xFFD92038),
    onError = Color.White,
    errorContainer = Color(0xFFFFDDE1),
    onErrorContainer = Color(0xFF4B000C),
    background = Color(0xFFF4F7FB),
    onBackground = Color(0xFF0D1824),
    surface = Color(0xFFF4F7FB),
    onSurface = Color(0xFF0D1824),
    // Tüm yüzey tonları tanımlı: eksik olanlar Android 11 ve altında Material'ın mor varsayılanına düşer.
    surfaceDim = Color(0xFFDAE4F0),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEDF2F8),
    surfaceContainer = Color(0xFFE4ECF5),
    surfaceContainerHigh = Color(0xFFDAE4F0),
    surfaceContainerHighest = Color(0xFFCEDBE9),
    surfaceVariant = Color(0xFFD9E3EE),
    onSurfaceVariant = Color(0xFF46596B),
    outline = Color(0xFF697E92),
    outlineVariant = Color(0xFFD4DFEC),
    inverseSurface = Color(0xFF0E1722),
    inverseOnSurface = Color(0xFFF4F7FB),
    inversePrimary = Color(0xFF2CF5D2),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF2CF5D2),
    onPrimary = Color(0xFF002620),
    primaryContainer = Color(0xFF073A34),
    onPrimaryContainer = Color(0xFF94FFE9),
    secondary = Color(0xFF56B4FF),
    onSecondary = Color(0xFF00243E),
    secondaryContainer = Color(0xFF0B3250),
    onSecondaryContainer = Color(0xFFCDE9FF),
    tertiary = Color(0xFF9E8CFF),
    onTertiary = Color(0xFF1C104F),
    tertiaryContainer = Color(0xFF2C1F66),
    onTertiaryContainer = Color(0xFFE3DDFF),
    error = Color(0xFFFF5468),
    onError = Color(0xFF4C000E),
    errorContainer = Color(0xFF6B0A1A),
    onErrorContainer = Color(0xFFFFD9DE),
    background = Color(0xFF060A0F),
    onBackground = Color(0xFFEAF2F8),
    surface = Color(0xFF060A0F),
    onSurface = Color(0xFFEAF2F8),
    surfaceDim = Color(0xFF03060A),
    surfaceBright = Color(0xFF1E2E42),
    surfaceContainerLowest = Color(0xFF03060A),
    surfaceContainerLow = Color(0xFF0C131C),
    surfaceContainer = Color(0xFF111B27),
    surfaceContainerHigh = Color(0xFF162333),
    surfaceContainerHighest = Color(0xFF1E2E42),
    surfaceVariant = Color(0xFF1A2838),
    onSurfaceVariant = Color(0xFF9FB2C6),
    outline = Color(0xFF5C7288),
    outlineVariant = Color(0xFF1E3042),
    inverseSurface = Color(0xFFEAF2F8),
    inverseOnSurface = Color(0xFF0D1824),
    inversePrimary = Color(0xFF007F73),
)

/** SwitchGuard Next cam yüzey, kenar ışığı ve telemetri parıltı tonları. */
@Immutable
data class NextColors(
    val glassFill: Color,
    val glassElevated: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val dockFill: Color,
    val dockBorder: Color,
    val glowPrimary: Color,
    val glowAzure: Color,
    val glowViolet: Color,
    val glowAlarm: Color,
    val glowAmber: Color,
    val subtleDivider: Color,
)

val DarkNextColors = NextColors(
    glassFill = Color(0xD9111B27),
    glassElevated = Color(0xEB172536),
    glassBorderTop = Color(0x3DB2F0FF),
    glassBorderBottom = Color(0x1456B4FF),
    dockFill = Color(0xFA0A121D),
    dockBorder = Color(0x4A4CEBD5),
    glowPrimary = Color(0xFF2CF5D2),
    glowAzure = Color(0xFF56B4FF),
    glowViolet = Color(0xFF9E8CFF),
    glowAlarm = Color(0xFFFF5468),
    glowAmber = Color(0xFFFFB74D),
    subtleDivider = Color(0x2694B8D8),
)

val LightNextColors = NextColors(
    glassFill = Color(0xF0FFFFFF),
    glassElevated = Color(0xFAFFFFFF),
    glassBorderTop = Color(0xCCB0C8DF),
    glassBorderBottom = Color(0x7A90ABC4),
    dockFill = Color(0xFCFAFCFF),
    dockBorder = Color(0xC295B5CE),
    glowPrimary = Color(0xFF008A7D),
    glowAzure = Color(0xFF0066CC),
    glowViolet = Color(0xFF5B4CE6),
    glowAlarm = Color(0xFFD92038),
    glowAmber = Color(0xFFD97706),
    subtleDivider = Color(0x2B1E3A5F),
)

val LocalNextColors = staticCompositionLocalOf { DarkNextColors }

/** Durum renkleri: temadan bağımsız, anlamı sabit. */
object StatusColors {
    val online = Color(0xFF19C37D)
    val offline = Color(0xFFE5394E)
    val warning = Color(0xFFF59E0B)
}

/** Koyu tema mı: kutucuk tonu ve marka geçişleri buna göre seçilir. */
val LocalDarkTheme = staticCompositionLocalOf { false }

object Brand {
    /** Açık cihaz kutucuğu ve koruma kartı: zümrüt-camgöbeği → derin petrol geçişi. Üstündeki yazı her zaman beyazdır. */
    fun active(dark: Boolean): Brush = Brush.linearGradient(
        if (dark) listOf(Color(0xFF078E7E), Color(0xFF05425A)) else listOf(Color(0xFF00A896), Color(0xFF006D77)),
    )

    /** Koruma kartı (izleme canlı): derin obsidiyen-petrol geçişi. */
    fun guard(dark: Boolean): Brush = Brush.linearGradient(
        if (dark) listOf(Color(0xFF066E6C), Color(0xFF082B47)) else listOf(Color(0xFF008C80), Color(0xFF054166)),
    )

    /** Sorun var (bağlantı koptu, oturum düştü): amber-kızıl geçiş. */
    fun problem(dark: Boolean): Brush = Brush.linearGradient(
        if (dark) listOf(Color(0xFFC2491E), Color(0xFF7D1628)) else listOf(Color(0xFFDF5E26), Color(0xFFB71C32)),
    )

    val onActive = Color.White

    /** Beyaz zemin üstündeki marka rengi (açık cihazın beyaz güç düğmesi). */
    val deep = Color(0xFF006D63)

    /** Alarm kırmızısı: alarm seçimi, çevrimdışı kart kenarı, alarm satırı simgesi. */
    val alarm = Color(0xFFE62E45)

    /** Alarm kırmızısının üstündeki yazı. */
    val onAlarm = Color.White

    /** Sorunlu (çevrimdışı) kartın zemini: koyuda derin kızıl-obsidiyen, açıkta yumuşak mercan. */
    fun warnTile(dark: Boolean): Color = if (dark) Color(0xFF3A161E) else Color(0xFFFFEBEE)

    /** Uyarı şeridi (çevrimdışı cihaz): koyuda derin kehribar, açıkta krem. */
    fun warnContainer(dark: Boolean): Color = if (dark) Color(0xFF382912) else Color(0xFFFFF3DC)

    /** Uyarı şeridinin yazısı. */
    fun onWarnContainer(dark: Boolean): Color = if (dark) Color(0xFFFFE0A6) else Color(0xFF5C3A00)

    /** Tetikleyici ("Eğer") vurgusu: endüstriyel kehribar. */
    val amber = Color(0xFFF5A623)

    /** Mavi vurgu ("İse" rozeti, bilgi). */
    val blue = Color(0xFF3898FF)

    /** Tam ekran alarmın zemini: parlak kızıldan derin obsidiyen-kızılına. */
    val alarmScreen: Brush = Brush.verticalGradient(listOf(Color(0xFFD92038), Color(0xFF9C1124), Color(0xFF4F0712)))
}

/** Kartların ve kutucukların zemini: açık temada porselen beyazı, koyu temada obsidiyen çelik. */
@Composable
@ReadOnlyComposable
fun tileColor(): Color =
    if (LocalDarkTheme.current) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest

/** Kutucuğun üstündeki yükseltilmiş öğelerin (simge zemini, kapalı kanal düğmesi) tonu. */
@Composable
@ReadOnlyComposable
fun raisedOnTile(): Color =
    if (LocalDarkTheme.current) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val AppFontFamily = FontFamily(
    Font(
        resId = R.font.roboto,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.roboto,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        resId = R.font.roboto,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        resId = R.font.roboto,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
        resId = R.font.roboto,
        weight = FontWeight.ExtraBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(800)),
    ),
)

/** Canlı telemetri değerleri (watt, saat, sayaç) için sabit genişlikli rakam stili. */
val TabularStyle = TextStyle(fontFeatureSettings = "tnum")

private val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.02f).em),
        displayMedium = displayMedium.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.02f).em),
        displaySmall = displaySmall.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.02f).em),
        headlineLarge = headlineLarge.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.02f).em),
        headlineMedium = headlineMedium.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.02f).em),
        headlineSmall = headlineSmall.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.Bold, letterSpacing = (-0.02f).em),
        titleLarge = titleLarge.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01f).em),
        titleMedium = titleMedium.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.01f).em),
        titleSmall = titleSmall.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold),
        bodyLarge = bodyLarge.copy(fontFamily = AppFontFamily),
        bodyMedium = bodyMedium.copy(fontFamily = AppFontFamily),
        bodySmall = bodySmall.copy(fontFamily = AppFontFamily),
        labelLarge = labelLarge.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold),
        labelMedium = labelMedium.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold, letterSpacing = 0.03f.em),
        labelSmall = labelSmall.copy(fontFamily = AppFontFamily, fontWeight = FontWeight.Bold, letterSpacing = 0.08f.em),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwitchGuardTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    // TV'de her zaman koyu tema: oturma odası ışığında açık zemin göz yorar; Google TV dili de koyudur.
    val tv = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) }
    val dark = tv || isSystemInDarkTheme()
    val scheme = if (dark) Dark else Light
    val nextColors = if (dark) DarkNextColors else LightNextColors
    // Durum/gezinme çubuğu simgeleri temanın gerçek rengine uysun (sistemin gece modu ara ayarlarında
    // ör. "bedtime" otomatik algılama yanılabiliyor).
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = scheme, shapes = AppShapes, typography = AppTypography) {
        CompositionLocalProvider(
            LocalDarkTheme provides dark,
            LocalNextColors provides nextColors,
        ) {
            // TV'de kumandayla gezilir: seçili öğe, Material'ın hafif odak katmanıyla seçilmiyor.
            // Odak katmanını belirginleştir (dokunmatik cihazlarda varsayılanlar kalır).
            if (tv) {
                CompositionLocalProvider(
                    LocalRippleConfiguration provides RippleConfiguration(
                        rippleAlpha = RippleAlpha(draggedAlpha = 0.16f, focusedAlpha = 0.16f, hoveredAlpha = 0.08f, pressedAlpha = 0.24f),
                    ),
                    content = content,
                )
            } else {
                content()
            }
        }
    }
}
