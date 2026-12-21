package com.drivedeck.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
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
enum class ThemeId { SIGNATURE, MINIMAL, MUSIC, COCKPIT, MIDNIGHT, SUNLIGHT }

enum class DockPosition { BOTTOM, LEFT, RIGHT }

enum class BackgroundStyle { THEME, GLOW, METALLIC, SOLID, IMAGE }

/** Sulley "Desert Night" colours. Flat: no gradients anywhere. */
object Brand {
    val Background = Color(0xFF1F1B17)
    val Card = Color(0xFF2B2620)
    val Border = Color(0xFF3D362E)
    val Text = Color(0xFFEFE6D6)
    val TextDim = Color(0xFFB8AB96)
    val TextFaint = Color(0xFF908471)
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
    val prayerBg: Color = Color(0xFF2D3B27),
    val prayerStroke: Color = Color(0xFF42553C),
    val prayerText: Color = Color(0xFFB9CDB4),
    /** Always false now: the design is flat. Kept so older layouts compile unchanged. */
    val gradients: Boolean = false,
    /** Light background (Sunlight): Material gets a light scheme. */
    val light: Boolean = false,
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
        bg = Brand.Background, card = Brand.Card, cardHi = Color(0xFF332D26), stroke = Brand.Border,
        accent = Brand.Saffron, accent2 = Brand.Brick, metallic = Color(0xFF3A4A35),
        text = Brand.Text, textDim = Brand.TextDim, textFaint = Brand.TextFaint, onAccent = Brand.Background,
    )
    private val minimal = signature.copy(theme = ThemeId.MINIMAL, bg = Color(0xFF1A1714), card = Color(0xFF25211C), cardHi = Color(0xFF2D2822))
    private val music = signature.copy(theme = ThemeId.MUSIC)
    private val cockpit = signature.copy(theme = ThemeId.COCKPIT)
    /** Low-brightness twin of Desert Night for after sunset. */
    private val midnight = SulleyColors(
        theme = ThemeId.MIDNIGHT,
        bg = Color(0xFF15120F), card = Color(0xFF1F1B17), cardHi = Color(0xFF26211C), stroke = Color(0xFF2E2822),
        accent = Color(0xFFD99A3A), accent2 = Color(0xFFC75836), metallic = Color(0xFF26301F),
        text = Color(0xFFDCD2C1), textDim = Color(0xFFA0937F), textFaint = Color(0xFF766B5C), onAccent = Color(0xFF15120F),
        olive = Color(0xFF809879), prayerBg = Color(0xFF212B1D), prayerStroke = Color(0xFF314029), prayerText = Color(0xFFA5B8A0),
    )

    /**
     * Daylight theme for direct sun: white cards on warm paper, near-black text and a deep
     * amber accent. Every text colour keeps at least 7:1 contrast on its card (amber 5:1).
     */
    private val sunlight = SulleyColors(
        theme = ThemeId.SUNLIGHT,
        bg = Color(0xFFEFE8DB), card = Color(0xFFFFFFFF), cardHi = Color(0xFFE6DDCC), stroke = Color(0xFFB9AA92),
        accent = Color(0xFFA65A00), accent2 = Color(0xFFB0381A), metallic = Color(0xFFC9D6C3),
        text = Color(0xFF0F0C09), textDim = Color(0xFF3D342A), textFaint = Color(0xFF5E5345), onAccent = Color(0xFFFFFFFF),
        olive = Color(0xFF3D6B35), prayerBg = Color(0xFFDCE8D5), prayerStroke = Color(0xFF7FA077), prayerText = Color(0xFF2A4A24),
        light = true,
    )

    fun of(id: ThemeId, accentOverride: Color? = null): SulleyColors {
        val base = when (id) {
            ThemeId.SIGNATURE -> signature
            ThemeId.MINIMAL -> minimal
            ThemeId.MUSIC -> music
            ThemeId.COCKPIT -> cockpit
            ThemeId.MIDNIGHT -> midnight
            ThemeId.SUNLIGHT -> sunlight
        }
        // Light accents (cream, cyan…) vanish on white, so Sunlight keeps its own amber.
        if (accentOverride == null || base.light) return base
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
    val scheme = if (colors.light) lightColorScheme(
        primary = colors.accent, onPrimary = colors.onAccent, secondary = colors.accent2,
        background = colors.bg, onBackground = colors.text, surface = colors.card, onSurface = colors.text,
        surfaceVariant = colors.cardHi, onSurfaceVariant = colors.textDim, outline = colors.stroke,
        surfaceContainerHigh = colors.cardHi, surfaceContainer = colors.card,
    ) else darkColorScheme(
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
