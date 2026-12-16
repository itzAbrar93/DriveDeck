package com.drivedeck.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drivedeck.app.R

val CardShape = RoundedCornerShape(28.dp)

/** Minimum touch target for anything used while driving. */
val TouchTarget = 56.dp

/** Clickable with a soft spring press-in instead of a ripple. Optional long-press. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.pressable(enabled: Boolean = true, onLongClick: (() -> Unit)? = null, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.6f, stiffness = 700f), label = "press")
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .combinedClickable(interactionSource = source, indication = null, enabled = enabled,
            onLongClick = onLongClick, onClick = onClick)
}

@Composable
fun DeckCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    padding: Dp = 20.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = Sulley.colors
    var m = modifier
    if (onClick != null) m = m.pressable(onClick = onClick)
    Box(
        m.clip(CardShape).background(c.cardBrush).border(1.dp, c.stroke, CardShape).padding(padding),
        content = content,
    )
}

/**
 * Sulley's main card: frosted fill and a hairline edge. With [glow], a cyan-to-purple
 * outline and soft coloured shadow mark the card that matters most (the player).
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    glow: Boolean = false,
    onClick: (() -> Unit)? = null,
    padding: Dp = 20.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val c = Sulley.colors
    var m = modifier
    if (onClick != null) m = m.pressable(onClick = onClick)
    if (glow && c.gradients) m = m.shadow(14.dp, CardShape, clip = false, ambientColor = c.accent.copy(alpha = 0.6f), spotColor = c.accent2.copy(alpha = 0.6f))
    val edge = if (glow) Brush.linearGradient(listOf(c.accent.copy(alpha = 0.8f), c.accent2.copy(alpha = 0.8f))) else c.edgeBrush
    Box(
        m.clip(CardShape).then(if (glow) Modifier.background(c.bg) else Modifier).background(c.glassBrush).border(if (glow) 1.5.dp else 1.dp, edge, CardShape).padding(padding),
        content = content,
    )
}

@Composable
fun RoundButton(
    icon: ImageVector,
    size: Dp,
    onClick: () -> Unit,
    bg: Color? = null,
    brush: Brush? = null,
    tint: Color? = null,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val c = Sulley.colors
    var m = Modifier.size(size).alpha(if (enabled) 1f else 0.35f).pressable(enabled = enabled, onClick = onClick).clip(shape)
    m = if (brush != null) m.background(brush) else m.background(bg ?: c.cardHi)
    Box(m, contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription, tint = tint ?: c.text, modifier = Modifier.size(size * 0.48f))
    }
}

@Composable
fun Chip(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, tint: Color? = null) {
    val c = Sulley.colors
    Row(
        modifier.heightIn(min = 48.dp).pressable(onClick = onClick).clip(RoundedCornerShape(18.dp)).background(c.cardHi)
            .border(1.dp, c.stroke, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, tint = tint ?: c.accent, modifier = Modifier.size(22.dp))
        Text(label, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), color = Sulley.colors.textFaint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.4.sp, modifier = modifier)
}

/** Segmented choice button. */
@Composable
fun Segment(label: String, selected: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Sulley.colors
    Box(
        modifier.heightIn(min = 48.dp).alpha(if (enabled) 1f else 0.4f).pressable(enabled = enabled, onClick = onClick)
            .clip(RoundedCornerShape(16.dp)).background(if (selected) c.accent else c.cardHi)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = if (selected) c.onAccent else c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    val c = Sulley.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = TouchTarget).alpha(if (enabled) 1f else 0.4f)
            .pressable(enabled = enabled) { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = c.text, fontSize = 17.sp, modifier = Modifier.weight(1f))
        Switch(checked, onChange, enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent,
                uncheckedTrackColor = c.cardHi, uncheckedBorderColor = c.stroke, uncheckedThumbColor = c.textDim))
    }
}

/** The S mark. */
@Composable
fun SulleyMark(size: Dp, tint: Color = Sulley.colors.accent, modifier: Modifier = Modifier) {
    Icon(painterResource(R.drawable.ic_sulley_mark), null, tint = tint, modifier = modifier.size(size))
}

/** Card section used by Settings / Studio / Diagnostics. */
@Composable
fun Section(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = Sulley.colors
    androidx.compose.foundation.layout.Column(
        modifier.fillMaxWidth().clip(CardShape).background(c.card).border(1.dp, c.stroke, CardShape).padding(20.dp)
    ) {
        SectionLabel(title)
        androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
        content()
    }
}
