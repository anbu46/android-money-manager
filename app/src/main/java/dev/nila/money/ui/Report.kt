package dev.nila.money.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nila.money.domain.*
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun Report(data: Ledger, summary: Summary, nav: Navigation) {
    val months = remember(summary.month, data) {
        (5L downTo 0L).map { data.summary(summary.month.minusMonths(it)) }
    }
    val groups = remember(summary) { summary.spending.entries.sortedByDescending { it.value } }
    val shades = groups.map { tint(data.byId.getValue(it.key).tint) }
    val parts = groups.map { it.value.toFloat() / summary.expenses }
    val progress = remember(summary) { Animatable(0f) }
    LaunchedEffect(summary) { progress.animateTo(1f, tween(720, easing = FastOutSlowInEasing)) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = gap) {
        item {
            Panel {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Cash flow", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Legend("Income", colors.primary)
                        Legend("Expenses", colors.tertiary)
                    }
                    val max = months.maxOf { maxOf(it.income, it.expenses) }.coerceAtLeast(1L)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (point in months) {
                            val selected = point.month == summary.month
                            val name = point.month.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                            val content = if (LocalHidden.current) name else
                                "$name, income ${money(point.income)}, expenses ${money(point.expenses)}"
                            Column(Modifier.weight(1f).clip(SmallShape)
                                .background(if (selected) colors.primary.copy(alpha = .09f) else Color.Transparent)
                                .clickable(enabled = point.month.year >= 1900) { nav.month = point.month }
                                .semantics { contentDescription = content }
                                .padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(Modifier.height(110.dp), verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    for (income in listOf(true, false)) {
                                        val value = if (income) point.income else point.expenses
                                        val color = if (income) colors.primary else colors.tertiary
                                        val ratio = value.toFloat() / max
                                        Box(Modifier.width(10.dp).fillMaxHeight((ratio * progress.value).coerceAtLeast(.024f))
                                            .clip(CircleShape).background(if (value == 0L) colors.outlineVariant else color))
                                    }
                                }
                                Spacer(Modifier.height(9.dp))
                                Caption(name, color = if (selected) colors.primary else muted)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Caption("${summary.month.format(monthFormat)} net", Modifier.weight(1f))
                        Amount(summary.net, size = 19)
                    }
                }
            }
        }
        if (groups.isEmpty()) {
            item {
                Blank(Mark.Plan, "Nothing spent this month", "Log an expense to see the category breakdown.",
                    "Add transaction") { nav.edit(Editor.Transaction()) }
            }
        } else {
            item {
                Panel {
                    Column(Modifier.padding(18.dp).fillMaxWidth(), verticalArrangement = gap) {
                        Text("Where it went", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Box(Modifier.size(188.dp).align(Alignment.CenterHorizontally), contentAlignment = Alignment.Center) {
                            val base = colors.surfaceVariant
                            Canvas(Modifier.fillMaxSize()) {
                                val width = 19.dp.toPx()
                                val arcSize = Size(size.width - width, size.height - width)
                                val origin = Offset(width / 2, width / 2)
                                drawCircle(base, (size.minDimension - width) / 2, style = Stroke(width))
                                var start = -90f
                                parts.forEachIndexed { i, proportion ->
                                    val sweep = 360f * proportion * progress.value
                                    val space = if (parts.size == 1) 0f else (sweep * .08f).coerceAtMost(3f)
                                    drawArc(shades[i], start + space / 2, sweep - space, false,
                                        origin, arcSize, style = Stroke(width))
                                    start += sweep
                                }
                            }
                            Column(Modifier.widthIn(max = 134.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Caption("Total spent")
                                Amount(summary.expenses, size = 21)
                            }
                        }
                        Caption("Tap a category to see its transactions.")
                    }
                }
            }
            items(groups, key = { it.key }) { (id, total) ->
                val category = data.byId.getValue(id)
                val share = (100.0 * total / summary.expenses).roundToInt()
                Panel {
                    Row(Modifier.fillMaxWidth().clickable { nav.activity(id) }.padding(15.dp),
                        Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Token(category.glyph.mark(), tint(category.tint))
                        Column(Modifier.weight(1f)) {
                            Text(category.name, fontWeight = FontWeight.Medium)
                            Caption(if (share == 0) "<1% of expenses" else "$share% of expenses")
                        }
                        Amount(total)
                    }
                }
            }
        }
    }
}

@Composable
private fun Legend(label: String, tint: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(tint))
        Caption(label)
    }
}

@Composable
fun Budgets(data: Ledger, summary: Summary, nav: Navigation, copy: (YearMonth) -> Unit) {
    val limits = summary.limits.filter { it.category != OVERALL }.sortedByDescending { it.progress(summary.spent(it.category)) }
    val overall = summary.overall
    val missing = data.budgets.any { old -> old.month == summary.month.minusMonths(1) &&
        summary.limits.none { it.category == old.category } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = gap) {
        if (overall != null) {
            item {
                Panel {
                    Column(Modifier.fillMaxWidth().clickable { nav.edit(Editor.Limit(overall)) }.padding(19.dp),
                        verticalArrangement = gap) {
                        BudgetMeter(overall, summary.expenses, "Monthly budget", colors.primary)
                        summary.dailyRoom(nav.today)?.let { daily ->
                            HorizontalDivider(color = colors.outlineVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Caption("Daily amount left", Modifier.weight(1f))
                                Amount(daily, color = colors.primary, size = 21)
                            }
                            Caption("Remaining budget divided by days left, including today for the current month.")
                        }
                    }
                }
            }
        } else item {
            Blank(Mark.Plan, "Set a spending limit", "Track all expenses against one monthly amount.",
                "Set monthly budget") { nav.edit(Editor.Limit()) }
        }
        if (missing && !nav.sample) item {
            Panel { Option(Mark.In, "Copy last month’s limits", "Keep existing budgets", colors.secondary) { copy(summary.month) } }
        }
        item {
            Heading("By category", "Add limit") {
                val next = data.categories.firstOrNull { c -> c.type == FlowType.EXPENSE && limits.none { it.category == c.id } }
                if (next != null) nav.edit(Editor.Limit(Budget(nav.month, next.id, 0)))
                else nav.edit(Editor.Limit(limits.firstOrNull()))
            }
        }
        if (limits.isEmpty()) item {
            Caption("Set a limit for food, travel or another expense category. Category limits are independent of the monthly budget.")
        }
        items(limits, key = { it.category }) { limit ->
            val group = data.byId.getValue(limit.category)
            Panel {
                Column(Modifier.fillMaxWidth().clickable { nav.edit(Editor.Limit(limit)) }.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BudgetMeter(limit, summary.spent(group.id), group.name, tint(group.tint))
                }
            }
        }
        if (summary.limits.isNotEmpty()) item { Caption("Tap a budget to edit its amount or remove it.") }
    }
}
