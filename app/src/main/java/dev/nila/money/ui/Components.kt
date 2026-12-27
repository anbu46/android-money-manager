package dev.nila.money.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nila.money.domain.*

val CardShape = RoundedCornerShape(26.dp)
val SmallShape = RoundedCornerShape(16.dp)
val LocalHidden = staticCompositionLocalOf { false }
val gap = Arrangement.spacedBy(14.dp)

/**
 * Gentle staggered entrance for list content. [index] caps the delay so long
 * lists still feel instant.
 */
@Composable
fun Modifier.entrance(index: Int = 0): Modifier {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((index.coerceIn(0, 8) * 42).toLong())
        shown.animateTo(1f, spring(dampingRatio = .82f, stiffness = 260f))
    }
    return graphicsLayer {
        alpha = shown.value
        translationY = (1f - shown.value) * 26f
        scaleX = .985f + .015f * shown.value
        scaleY = .985f + .015f * shown.value
    }
}

/** Subtle press shrink for tappable rows and cards. */
@Composable
fun Modifier.pressScale(source: MutableInteractionSource): Modifier {
    val pressing by source.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (pressing) .975f else 1f, spring(dampingRatio = .7f, stiffness = 420f), label = "Press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(CardShape).background(colors.surface)
        .border(1.dp, colors.outlineVariant.copy(alpha = if (isAmoled) 1f else .64f), CardShape), content = content)
}

@Composable
fun Heading(title: String, action: String? = null, onClick: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 38.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = 19.sp, letterSpacing = (-.5).sp, fontWeight = FontWeight.SemiBold)
        if (action != null) TextButton(onClick, contentPadding = PaddingValues(horizontal = 4.dp)) { Text(action) }
    }
}

@Composable
fun Caption(text: String, modifier: Modifier = Modifier, color: Color = muted) {
    Text(text, modifier, color = color, fontSize = 13.sp, lineHeight = 18.sp)
}

@Composable
fun Amount(value: Long, modifier: Modifier = Modifier, color: Color = colors.onSurface,
           size: Int = 16, sign: String = "", bold: Boolean = true) {
    val label = if (LocalHidden.current) "₹ ••••" else sign + money(value)
    val adjusted = when {
        label.length > 17 -> size * .69f
        label.length > 13 -> size * .82f
        else -> size.toFloat()
    }
    Text(label, modifier, color = color, fontSize = adjusted.sp, lineHeight = (adjusted * 1.2).sp,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
        letterSpacing = (-adjusted * .028f).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
fun Token(icon: Mark, color: Color, size: Int = 44) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * .35f).dp)).background(color.copy(alpha = .13f)),
        contentAlignment = Alignment.Center) { Symbol(icon, color, (size * .5f).dp) }
}

@Composable
fun Choice(label: String, selected: Boolean, selectedTint: Color = colors.primary, onClick: () -> Unit) {
    val fill by animateColorAsState(if (selected) selectedTint.copy(alpha = .15f) else colors.surfaceVariant,
        label = "Choice fill")
    Box(Modifier.heightIn(min = 46.dp).clip(CircleShape).background(fill)
        .semantics { this.selected = selected }.clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 9.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (selected) selectedTint else muted, fontWeight = FontWeight.Medium, fontSize = 14.sp)
    }
}

@Composable
fun Rail(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically, content)
}

@Composable
fun Bar(value: Float, color: Color) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(value) {
        progress.animateTo(value.coerceIn(0f, 1f), spring(dampingRatio = .85f, stiffness = 120f))
    }
    Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(colors.surfaceVariant)
        .semantics { progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(0f, 1f), 0f..1f) }) {
        Canvas(Modifier.matchParentSize()) {
            val width = size.width * progress.value
            drawRoundRect(Brush.horizontalGradient(listOf(color.copy(alpha = .72f), color)),
                size = size.copy(width = width),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2))
        }
    }
}

@Composable
fun Primary(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val press = remember { MutableInteractionSource() }
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 54.dp).pressScale(press),
        enabled = enabled, shape = SmallShape, interactionSource = press) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Option(icon: Mark, name: String, description: String? = null, color: Color = colors.primary,
           onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        Token(icon, color, 40)
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            if (description != null) Caption(description)
        }
        Symbol(Mark.Right, muted, 17.dp)
    }
}

@Composable
fun Blank(icon: Mark, title: String, detail: String, button: String? = null, action: () -> Unit = {}) {
    Panel {
        Column(Modifier.padding(21.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Token(icon, colors.secondary, 46)
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 19.sp)
            Text(detail, color = muted, fontSize = 15.sp, lineHeight = 21.sp)
            if (button != null) Primary(button, onClick = action)
        }
    }
}

@Composable
fun Confirm(title: String, message: String, action: String, dismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(onDismissRequest = dismiss, title = { Text(title) }, text = { Text(message) },
        dismissButton = { TextButton(dismiss) { Text("Cancel") } },
        confirmButton = { TextButton(onConfirm) { Text(action, color = colors.error) } })
}

@Composable
fun EventRow(data: Ledger, item: Entry, onClick: (() -> Unit)?) {
    val category = data.category(item)
    val income = data.isIncome(item)
    val modifier = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    Row(Modifier.fillMaxWidth().then(modifier).padding(horizontal = 15.dp, vertical = 13.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Token(category.glyph.mark(), tint(category.tint))
        Column(Modifier.weight(1f)) {
            Text(item.note.ifBlank { category.name }, fontWeight = FontWeight.Medium, fontSize = 16.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Caption(item.date.format(dateFormat) + " · " + item.method.label +
                if (item.ref.isNotBlank()) " · UPI ${item.ref.takeLast(6)}" else "")
            if (item.source != Source.MANUAL || item.bank.isNotEmpty()) {
                Caption(listOf(item.bank, item.source.label).filter(String::isNotBlank).joinToString(" · "),
                    color = colors.secondary)
            }
        }
        Box(Modifier.widthIn(max = 144.dp)) {
            Amount(item.paise, color = if (income) colors.primary else colors.onSurface, sign = if (income) "+" else "−")
        }
    }
}
