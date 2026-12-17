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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontVariation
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

/** Sulley "Desert Night" colours. Flat: no gradients anywhere. */
object Brand {
    val Background = Color(0xFF15120F)
    val Card = Color(0xFF1F1B17)
    val Border = Color(0xFF2E2822)
    val Text = Color(0xFFEFE6D6)
    val TextDim = Color(0xFFA89B87)
    val TextFaint = Color(0xFF7D7262)
    /** Saffron: the main accent. */
    val Saffron = Color(0xFFF2A93B)
    /** Brick: secondary accent, also the over-limit colour. */
    val Brick = Color(0xFFE0643C)
    /** Olive: connected/ok states and the prayer card. */
    val Olive = Color(0xFF8FA98A)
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
    val olive: Color = Brand.Olive,
    /** Prayer card: deep olive fill, edge and text. */
    val prayerBg: Color = Color(0xFF24301F),
    val prayerStroke: Color = Color(0xFF344430),
    val prayerText: Color = Color(0xFFB9CDB4),
    /** Always false now: the design is flat. Kept so older layouts compile unchanged. */
    val gradients: Boolean = false,
) {
    val warn get() = accent
    val danger get() = accent2
    val good get() = olive
    val cardBrush: Brush get() = SolidColor(card)
    val glassBrush: Brush get() = SolidColor(card)
    val edgeBrush: Brush get() = SolidColor(stroke)
    val accentBrush: Brush get() = SolidColor(accent)
}

object SulleyPalettes {
    private val signature = SulleyColors(
        theme = ThemeId.SIGNATURE,
        bg = Brand.Background, card = Brand.Card, cardHi = Color(0xFF26211C), stroke = Brand.Border,
        accent = Brand.Saffron, accent2 = Brand.Brick, metallic = Color(0xFF3A4A35),
        text = Brand.Text, textDim = Brand.TextDim, textFaint = Brand.TextFaint, onAccent = Brand.Background,
    )
    private val minimal = signature.copy(theme = ThemeId.MINIMAL, bg = Color(0xFF100E0C), card = Color(0xFF1A1714), cardHi = Color(0xFF211D19))
    private val music = signature.copy(theme = ThemeId.MUSIC)
    private val cockpit = signature.copy(theme = ThemeId.COCKPIT)
    /** Low-brightness twin of Desert Night for after sunset. */
    private val midnight = SulleyColors(
        theme = ThemeId.MIDNIGHT,
        bg = Color(0xFF0B0908), card = Color(0xFF141210), cardHi = Color(0xFF191613), stroke = Color(0xFF221E19),
        accent = Color(0xFFB98232), accent2 = Color(0xFFA84B2D), metallic = Color(0xFF26301F),
        text = Color(0xFFBDB3A3), textDim = Color(0xFF857A6A), textFaint = Color(0xFF5E554A), onAccent = Color(0xFF0B0908),
        olive = Color(0xFF6C8068), prayerBg = Color(0xFF161D13), prayerStroke = Color(0xFF212B1E), prayerText = Color(0xFF8C9C88),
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
            red = accentOverride.red * 0.76f, green = accentOverride.green * 0.76f, blue = accentOverride.blue * 0.76f,
        ) else accentOverride
        return base.copy(accent = a)
    }

    /** Accent swatches in Sulley Studio (null = theme default, saffron). */
    val accentChoices: List<Color?> = listOf(
        null, Brand.Brick, Brand.Olive, Brand.Text, Color(0xFF56C7ED), Color(0xFF9868CF),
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

@OptIn(ExperimentalTextApi::class)
object Fonts {
    private fun manrope(w: Int) = Font(R.font.manrope, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    private fun shoulders(w: Int) = Font(R.font.big_shoulders_display, FontWeight(w),
        variationSettings = FontVariation.Settings(FontVariation.weight(w)))

    /** Manrope for all text (variable font, 400–800). Arabic falls back to the system face. */
    val Ui = FontFamily(manrope(400), manrope(500), manrope(600), manrope(700), manrope(800))
    /** Big Shoulders Display for numbers: clock, speed, prayer time, temperature. */
    val Num = FontFamily(shoulders(600), shoulders(800))
    @Deprecated("Use Num", ReplaceWith("Num")) val Dot get() = Num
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
