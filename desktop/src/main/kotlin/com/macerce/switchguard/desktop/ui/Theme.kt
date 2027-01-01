package com.macerce.switchguard.desktop.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.SystemFont
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.data.ConnState

// Telefondaki ui/theme/Theme.kt (2.86, "SwitchGuard Next") ile aynı renkler. Masaüstünde tema elle de seçilebilir
// (Store.theme); TV dalı yok. Cam yüzeyler NextChrome.kt'de.

private val Light = lightColorScheme(
    primary = Color(0xFF2B8E82),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9F2EC),
    onPrimaryContainer = Color(0xFF0E3530),
    secondary = Color(0xFF467EC2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFEEFF),
    onSecondaryContainer = Color(0xFF0F2A4D),
    tertiary = Color(0xFF7368C8),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEAE7FF),
    onTertiaryContainer = Color(0xFF1F1854),
    error = Color(0xFFCC4B5C),
    onError = Color.White,
    errorContainer = Color(0xFFFBE8EB),
    onErrorContainer = Color(0xFF581822),
    background = Color(0xFFF5F7FA),
    onBackground = Color(0xFF1C2735),
    surface = Color(0xFFF5F7FA),
    onSurface = Color(0xFF1C2735),
    // Tüm yüzey tonları tanımlı: eksik olanlar Android 11 ve altında Material'ın mor varsayılanına düşer.
    surfaceDim = Color(0xFFE0E8F1),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFEFF3F8),
    surfaceContainer = Color(0xFFE8EEF5),
    surfaceContainerHigh = Color(0xFFE0E8F1),
    surfaceContainerHighest = Color(0xFFD7E1EC),
    surfaceVariant = Color(0xFFE2EAF2),
    onSurfaceVariant = Color(0xFF5B6D80),
    outline = Color(0xFF7A8C9E),
    outlineVariant = Color(0xFFDAE3EE),
    inverseSurface = Color(0xFF151C27),
    inverseOnSurface = Color(0xFFF5F7FA),
    inversePrimary = Color(0xFF74D7C5),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF74D7C5),
    onPrimary = Color(0xFF0B2A26),
    primaryContainer = Color(0xFF1A3C39),
    onPrimaryContainer = Color(0xFFC2F2E8),
    secondary = Color(0xFF8AB9EE),
    onSecondary = Color(0xFF0F2740),
    secondaryContainer = Color(0xFF1B3048),
    onSecondaryContainer = Color(0xFFD6E9FF),
    tertiary = Color(0xFFB8AAEE),
    onTertiary = Color(0xFF22194A),
    tertiaryContainer = Color(0xFF2A2548),
    onTertiaryContainer = Color(0xFFE7E2FF),
    error = Color(0xFFEE838D),
    onError = Color(0xFF441118),
    errorContainer = Color(0xFF3A2029),
    onErrorContainer = Color(0xFFFAD7DB),
    background = Color(0xFF10151E),
    onBackground = Color(0xFFEEF3F8),
    surface = Color(0xFF10151E),
    onSurface = Color(0xFFEEF3F8),
    surfaceDim = Color(0xFF0C1017),
    surfaceBright = Color(0xFF2A364A),
    surfaceContainerLowest = Color(0xFF0C1017),
    surfaceContainerLow = Color(0xFF151C27),
    surfaceContainer = Color(0xFF1B2331),
    surfaceContainerHigh = Color(0xFF222C3D),
    surfaceContainerHighest = Color(0xFF2A364A),
    surfaceVariant = Color(0xFF232E3F),
    onSurfaceVariant = Color(0xFFA3B3C6),
    outline = Color(0xFF66788C),
    outlineVariant = Color(0xFF293648),
    inverseSurface = Color(0xFFEEF3F8),
    inverseOnSurface = Color(0xFF1C2735),
    inversePrimary = Color(0xFF2B8E82),
)

/** SwitchGuard Next ipeksi cam yüzey, fısıltı kenar ve pastel aurora parıltı tonları. */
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
    glassFill = Color(0xEB1A2230),
    glassElevated = Color(0xF5212B3C),
    glassBorderTop = Color(0x20DFECFA),
    glassBorderBottom = Color(0x08B8D0E8),
    dockFill = Color(0xF7161F2D),
    dockBorder = Color(0x28A8D8D0),
    glowPrimary = Color(0xFF74D7C5),
    glowAzure = Color(0xFF8AB9EE),
    glowViolet = Color(0xFFB8AAEE),
    glowAlarm = Color(0xFFEE838D),
    glowAmber = Color(0xFFE9BA77),
    subtleDivider = Color(0x1FAAC2DC),
)

val LightNextColors = NextColors(
    glassFill = Color(0xFAFFFFFF),
    glassElevated = Color(0xFFFFFFFF),
    glassBorderTop = Color(0x52CAD8E6),
    glassBorderBottom = Color(0x24B4C6D8),
    dockFill = Color(0xFAFFFFFF),
    dockBorder = Color(0x66CBD9E6),
    glowPrimary = Color(0xFF2B8E82),
    glowAzure = Color(0xFF467EC2),
    glowViolet = Color(0xFF7368C8),
    glowAlarm = Color(0xFFCC4B5C),
    glowAmber = Color(0xFFA86A28),
    subtleDivider = Color(0x1E203A58),
)

val LocalNextColors = staticCompositionLocalOf { DarkNextColors }

/** Durum renkleri: temadan bağımsız, anlamı sabit (telefondaki StatusColors + tepsi simgesi renkleri). */
object StatusColors {
    val online = Color(0xFF4CC69E)
    val offline = Color(0xFFE06674)
    val warning = Color(0xFFE5A952)

    private val live = Color(0xFF2E9E44)
    private val connecting = Color(0xFFF9A825)
    private val failing = Color(0xFFD32F2F)
    private val stopped = Color(0xFF9E9E9E)

    /** Tepsi simgesi: yeşil canlı, sarı bağlanıyor/sorgulama, kırmızı hata, gri durdu. */
    fun of(state: ConnState): Color = when (state) {
        ConnState.LIVE -> live
        ConnState.CONNECTING, ConnState.POLLING -> connecting
        ConnState.NO_INTERNET, ConnState.ERROR, ConnState.AUTH_ERROR -> failing
        ConnState.STOPPED -> stopped
    }
}

/** Koyu tema mı: kutucuk tonu ve marka geçişleri buna göre seçilir. */
val LocalDarkTheme = staticCompositionLocalOf { false }

object Brand {
    /** Açık cihaz kutucuğu ve koruma kartı: ipeksi deniz köpüğü → dingin petrol geçişi. Üstündeki yazı her zaman beyazdır. */
    fun active(dark: Boolean): Brush = Brush.linearGradient(
        if (dark) {
            listOf(Color(0xFF1D6F66), Color(0xFF1E6468), Color(0xFF20596A))
        } else {
            listOf(Color(0xFF38A396), Color(0xFF3C919E), Color(0xFF3F7FA6))
        },
    )

    /** Koruma kartı (izleme canlı): yumuşak ipeksi deniz-gece geçişi. */
    fun guard(dark: Boolean): Brush = Brush.linearGradient(
        if (dark) {
            listOf(Color(0xFF1A5C5C), Color(0xFF1B4E5D), Color(0xFF1D3E5E))
        } else {
            listOf(Color(0xFF2B8E82), Color(0xFF337C8C), Color(0xFF3B6A96))
        },
    )

    /** Sorun var (bağlantı koptu, oturum düştü): pastel terakota → kadife gül geçişi. */
    fun problem(dark: Boolean): Brush = Brush.linearGradient(
        if (dark) {
            listOf(Color(0xFF9A4D45), Color(0xFF813A3D), Color(0xFF682935))
        } else {
            listOf(Color(0xFFCE655B), Color(0xFFBB5256), Color(0xFFA84052))
        },
    )

    val onActive = Color.White

    /** Beyaz zemin üstündeki marka rengi (açık cihazın beyaz güç düğmesi). */
    val deep = Color(0xFF1F746A)

    /** Alarm kırmızısı: yumuşatılmış gül-mercan tonu. */
    val alarm = Color(0xFFDF5E6E)

    /** Alarm kırmızısının üstündeki yazı. */
    val onAlarm = Color.White

    /** Sorunlu (çevrimdışı) kartın zemini: koyuda yumuşak gül-alacakaranlık, açıkta pastel gül. */
    fun warnTile(dark: Boolean): Color = if (dark) Color(0xFF2F1F27) else Color(0xFFFDF0F2)

    /** Uyarı şeridi (çevrimdışı cihaz): koyuda yumuşak bal-sis, açıkta krem bal. */
    fun warnContainer(dark: Boolean): Color = if (dark) Color(0xFF30271B) else Color(0xFFFEF6E8)

    /** Uyarı şeridinin yazısı. */
    fun onWarnContainer(dark: Boolean): Color = if (dark) Color(0xFFF7DEB3) else Color(0xFF664516)

    /** Tetikleyici ("Eğer") vurgusu: yumuşak bal-kehribar. */
    val amber = Color(0xFFE9BA77)

    /** Mavi vurgu ("İse" rozeti, bilgi). */
    val blue = Color(0xFF6EA8E8)

    /** Tam ekran alarmın zemini: derin kadife erik-kızıl geçişi. */
    val alarmScreen: Brush = Brush.verticalGradient(listOf(Color(0xFF8C2538), Color(0xFF5A1627), Color(0xFF250B16)))
}

/** Kartların ve kutucukların zemini: açık temada bulut beyazı, koyu temada kadife gece arduvazı. */
@Composable
@ReadOnlyComposable
fun tileColor(): Color =
    if (LocalDarkTheme.current) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest

/** Kartın ince kenarlığı (Fluent "card stroke"). */
@Composable
@ReadOnlyComposable
fun cardStroke(): Color = LocalNextColors.current.glassBorderTop

/** Kenar çubuğunun zemini: pencere zemininden bir ton koyu/açık (Windows Ayarlar uygulaması gibi). */
@Composable
@ReadOnlyComposable
fun sidebarColor(): Color = if (LocalDarkTheme.current) Color(0xFF0C1017) else Color(0xFFEBF0F6)

/** Kutucuğun üstündeki yükseltilmiş öğelerin (simge zemini, kapalı kanal düğmesi) tonu. */
@Composable
@ReadOnlyComposable
fun raisedOnTile(): Color =
    if (LocalDarkTheme.current) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer

// Masaüstü: telefonun (2.86) yumuşak köşeleri bir boy küçük; Segoe UI ve telefondan bir boy küçük yazı ölçeği (fare ve
// 100–150 % ölçekli ekran için; telefonun 16 sp gövdesi masaüstünde iri durur).
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/** Canlı değerler (watt, saat, sayaç) için sabit genişlikli rakam stili. */
val TabularStyle = TextStyle(fontFeatureSettings = "tnum")

/** Windows'un arayüz yazı tipi; yoksa Skia benzerini seçer. */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val UiFont = FontFamily(
    SystemFont("Segoe UI", FontWeight.Normal),
    SystemFont("Segoe UI Semibold", FontWeight.SemiBold),
    SystemFont("Segoe UI", FontWeight.Bold),
    SystemFont("Segoe UI Semilight", FontWeight.Light),
)

private val AppTypography = Typography().run {
    fun TextStyle.ui(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
        copy(fontFamily = UiFont, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = 0.sp)
    copy(
        displayLarge = displayLarge.ui(48, 56, FontWeight.SemiBold),
        displayMedium = displayMedium.ui(40, 48, FontWeight.SemiBold),
        displaySmall = displaySmall.ui(34, 40, FontWeight.SemiBold),
        headlineLarge = headlineLarge.ui(28, 36, FontWeight.SemiBold),
        headlineMedium = headlineMedium.ui(26, 32, FontWeight.SemiBold),
        headlineSmall = headlineSmall.ui(24, 30, FontWeight.SemiBold),
        titleLarge = titleLarge.ui(18, 24, FontWeight.SemiBold),
        titleMedium = titleMedium.ui(15, 20, FontWeight.SemiBold),
        titleSmall = titleSmall.ui(14, 20, FontWeight.SemiBold),
        bodyLarge = bodyLarge.ui(14, 20),
        bodyMedium = bodyMedium.ui(13, 18),
        bodySmall = bodySmall.ui(12, 16),
        labelLarge = labelLarge.ui(13, 18, FontWeight.SemiBold),
        labelMedium = labelMedium.ui(12, 16),
        labelSmall = labelSmall.ui(11, 14),
    )
}

/** [theme]: "system" (Windows temasını izler), "light" ya da "dark" (bkz. Store.theme). */
@Composable
fun SwitchGuardTheme(theme: String = "system", content: @Composable () -> Unit) {
    val dark = when (theme) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, shapes = AppShapes, typography = AppTypography) {
        CompositionLocalProvider(LocalDarkTheme provides dark, LocalNextColors provides if (dark) DarkNextColors else LightNextColors, content = content)
    }
}
