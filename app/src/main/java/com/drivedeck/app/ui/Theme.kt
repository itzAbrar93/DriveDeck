package com.drivedeck.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.drivedeck.app.R
import com.drivedeck.app.data.AppSettings

/** Selectable looks. Each has its own tokens and dashboard layout. */
enum class ThemeId { SIGNATURE, MINIMAL, MUSIC, COCKPIT, MIDNIGHT }

enum class DockPosition { BOTTOM, LEFT, RIGHT }

enum class BackgroundStyle { THEME, GLOW, METALLIC, SOLID, IMAGE }

/** Sulley brand colours. */
object Brand {
    val Background = Color(0xFF080D17)
    val Card = Color(0xFF162032)
    val Blue = Color(0xFF56C7ED)
    val Metallic = Color(0xFF123F83)
    val Purple = Color(0xFF9868CF)
    val Text = Color(0xFFE7EFF8)
}

/** Colour tokens. Read them with `Sulley.colors` inside composables. */
@Immutable
data class SulleyColors(
    val theme: ThemeId,
    val bg: Color,
    val card: Color,
    val cardHi: Color,
    val stroke: Color,
    val accent: Color,
    val accent2: Color,
    val metallic: Color,
    val text: Color,
    val textDim: Color,
    val textFaint: Color,
    val onAccent: Color,
    /** Decorative glow/gradient allowed (off for Minimal and Midnight). */
    val gradients: Boolean,
) {
    val warn get() = Color(0xFFF5B942)
    val danger get() = Color(0xFFFF5A5F)
    val good get() = Color(0xFF3DD9A0)
    val cardBrush: Brush get() = if (gradients) Brush.verticalGradient(listOf(cardHi, card)) else Brush.verticalGradient(listOf(card, card))
    /** Frosted card fill: lighter at the top-start corner. */
    val glassBrush: Brush get() = if (gradients) Brush.linearGradient(listOf(cardHi.copy(alpha = 0.92f), card.copy(alpha = 0.80f)))
        else Brush.linearGradient(listOf(card, card))
    /** Hairline card edge, brighter at the top. */
    val edgeBrush: Brush get() = if (gradients) Brush.verticalGradient(listOf(stroke.copy(alpha = 1f).lighten(0.10f), stroke))
        else Brush.verticalGradient(listOf(stroke, stroke))
    val accentBrush: Brush get() = if (gradients) Brush.linearGradient(listOf(accent, accent2)) else Brush.linearGradient(listOf(accent, accent))
}

private fun Color.lighten(f: Float) = Color(red + (1 - red) * f, green + (1 - green) * f, blue + (1 - blue) * f, alpha)

object SulleyPalettes {
    private val signature = SulleyColors(
        theme = ThemeId.SIGNATURE,
        // Deep navy: darker than the brand card colour so the screen stays calm at night.
        bg = Color(0xFF04070D), card = Color(0xFF0C131F), cardHi = Color(0xFF111A29), stroke = Color(0xFF19243A),
        accent = Brand.Blue, accent2 = Brand.Purple, metallic = Color(0xFF0E3170),
        text = Brand.Text, textDim = Color(0xFF8B9DB5), textFaint = Color(0xFF56688A),
        onAccent = Brand.Background, gradients = true,
    )
    private val minimal = signature.copy(
        theme = ThemeId.MINIMAL, bg = Color(0xFF05080F), card = Color(0xFF0F1622), cardHi = Color(0xFF131B29),
        stroke = Color(0xFF1B2433), gradients = false,
    )
    private val music = signature.copy(theme = ThemeId.MUSIC, bg = Color(0xFF03060B), card = Color(0xFF0B121E))
    private val cockpit = signature.copy(
        theme = ThemeId.COCKPIT, bg = Color(0xFF05090F), card = Color(0xFF0F1828), cardHi = Color(0xFF15233A),
        stroke = Color(0xFF1D2E48), accent2 = Color(0xFFFF8A3D),
    )
    /** Low-brightness: near-black, dimmed text, no gradients. */
    private val midnight = SulleyColors(
        theme = ThemeId.MIDNIGHT,
        bg = Color(0xFF000000), card = Color(0xFF080B11), cardHi = Color(0xFF0D1118), stroke = Color(0xFF151A22),
        accent = Color(0xFF3E93B0), accent2 = Color(0xFF6E4E96), metallic = Color(0xFF0C2A57),
        text = Color(0xFFAEB8C5), textDim = Color(0xFF6E7987), textFaint = Color(0xFF454E5A),
        onAccent = Color(0xFF000000), gradients = false,
    )

    fun of(id: ThemeId, accentOverride: Color? = null): SulleyColors {
        val base = when (id) {
            ThemeId.SIGNATURE -> signature
            ThemeId.MINIMAL -> minimal
            ThemeId.MUSIC -> music
            ThemeId.COCKPIT -> cockpit
            ThemeId.MIDNIGHT -> midnight
        }
        if (accentOverride == null) return base
        // Midnight keeps its low brightness: the chosen accent is dimmed.
        val a = if (id == ThemeId.MIDNIGHT) accentOverride.copy(
            red = accentOverride.red * 0.78f, green = accentOverride.green * 0.78f, blue = accentOverride.blue * 0.78f,
        ) else accentOverride
        return base.copy(accent = a)
    }

    /** Accent swatches in Sulley Studio (null = theme default). */
    val accentChoices: List<Color?> = listOf(
        null, Color(0xFFE4A257), Brand.Blue, Brand.Purple, Color(0xFF3DD9A0), Color(0xFFFF6B6B), Color(0xFFF2D16B), Brand.Text,
    )
}

/** Night detection state; updated every minute by MainActivity. */
object ThemeState {
    var sunDown by mutableStateOf(true)

    /** Theme in effect: the night theme after sunset when auto switching is on. */
    fun activeTheme(): ThemeId =
        if (AppSettings.autoNight && sunDown) AppSettings.nightTheme else AppSettings.theme
}

val LocalSulleyColors = staticCompositionLocalOf { SulleyPalettes.of(ThemeId.SIGNATURE) }

object Sulley {
    val colors: SulleyColors
        @Composable @ReadOnlyComposable get() = LocalSulleyColors.current
}

object Fonts {
    val Ui = FontFamily(
        Font(R.font.space_grotesk_regular, FontWeight.Normal),
        Font(R.font.space_grotesk_medium, FontWeight.Medium),
        Font(R.font.space_grotesk_semibold, FontWeight.SemiBold),
        Font(R.font.space_grotesk_bold, FontWeight.Bold),
    )
    /** Dot-matrix display face for the clock and speed (Latin digits only). */
    val Dot = FontFamily(Font(R.font.doto_bold, FontWeight.Bold))
}

/** Short screens (1280x720 units report about 480dp high): tighter type and spacing. */
@Composable
fun isCompactHeight(): Boolean = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 560

/** Colours for the current settings + time of day. */
@Composable
fun rememberActiveColors(): SulleyColors {
    val id = ThemeState.activeTheme()
    val accent = AppSettings.accent
    return remember(id, accent) { SulleyPalettes.of(id, accent) }
}

@Composable
fun SulleyTheme(colors: SulleyColors = rememberActiveColors(), content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = colors.accent, onPrimary = colors.onAccent, secondary = colors.accent2,
        background = colors.bg, onBackground = colors.text, surface = colors.card, onSurface = colors.text,
        surfaceVariant = colors.cardHi, onSurfaceVariant = colors.textDim, outline = colors.stroke,
        surfaceContainerHigh = colors.cardHi, surfaceContainer = colors.card,
    )
    val typography = remember {
        val b = Typography()
        fun TextStyle.ui() = copy(fontFamily = Fonts.Ui)
        Typography(
            displayLarge = b.displayLarge.ui(), displayMedium = b.displayMedium.ui(), displaySmall = b.displaySmall.ui(),
            headlineLarge = b.headlineLarge.ui(), headlineMedium = b.headlineMedium.ui(), headlineSmall = b.headlineSmall.ui(),
            titleLarge = b.titleLarge.ui(), titleMedium = b.titleMedium.ui(), titleSmall = b.titleSmall.ui(),
            bodyLarge = b.bodyLarge.ui(), bodyMedium = b.bodyMedium.ui(), bodySmall = b.bodySmall.ui(),
            labelLarge = b.labelLarge.ui(), labelMedium = b.labelMedium.ui(), labelSmall = b.labelSmall.ui(),
        )
    }
    CompositionLocalProvider(LocalSulleyColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = typography) {
            ProvideTextStyle(TextStyle(fontFamily = Fonts.Ui, color = colors.text), content)
        }
    }
}
