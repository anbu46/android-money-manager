package dev.nila.money.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nila.money.domain.*
import java.time.YearMonth
import kotlin.math.abs

val pagePadding = PaddingValues(start = 18.dp, top = 9.dp, end = 18.dp, bottom = 28.dp)

@Composable
fun Home(data: Ledger, current: Summary, nav: Navigation, toggle: () -> Unit) {
    val amountsHidden = LocalHidden.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = gap) {
        item { BalanceCard(current, toggle) }
        if (data.entries.isEmpty() && data.budgets.isEmpty()) {
            item {
                Blank(Mark.Coin, "Start with one entry", "Add a payment or a payday. Your monthly totals and insights will update here.",
                    "Add first transaction") { nav.edit(Editor.Transaction()) }
            }
            item { Panel { Option(Mark.Play, "Explore a sample month", "Try Nila with example numbers", colors.secondary) { nav.setDemo(true) } } }
        } else {
            item {
                Panel {
                    val limit = current.overall
                    if (limit == null) {
                        Option(Mark.Plan, "Set a monthly budget", "See how much you have left to spend") {
                            nav.edit(Editor.Limit())
                        }
                    } else {
                        Column(Modifier.clickable { nav.move(Page.PLAN) }.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            BudgetMeter(limit, current.expenses, "Monthly budget", colors.primary)
                        }
                    }
                }
            }
            if (current.expenses > 0 && !amountsHidden) item {
                val previous = data.summary(current.month.minusMonths(1)).expenses
                val biggest = current.spending.maxByOrNull { it.value }!!
                val message = if (previous > 0) {
                    val difference = current.expenses - previous
                    when {
                        difference == 0L -> "Spending matches last month"
                        difference > 0 -> "${money(difference)} more than last month"
                        else -> "${money(-difference)} less than last month"
                    }
                } else "${data.byId.getValue(biggest.key).name} leads your spending"
                Panel { Option(Mark.Chart, message, "Explore spending insights", colors.secondary) { nav.move(Page.REPORT) } }
            }
            item {
                Column {
                    Heading("Recent activity", "View all") { nav.activity() }
                    if (current.entries.isEmpty()) {
                        Blank(Mark.Ledger, "A fresh month", "Use the plus button to log an entry, or pick a different month above.")
                    } else Panel {
                        current.entries.take(4).forEachIndexed { i, entry ->
                            if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp), color = colors.outlineVariant)
                            EventRow(data, entry) { nav.edit(Editor.Transaction(entry)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BalanceCard(summary: Summary, toggle: () -> Unit) {
    val hidden = LocalHidden.current
    Box(Modifier.fillMaxWidth().clip(CardShape)
        .background(Brush.linearGradient(listOf(Color(0xFF192642), Color(0xFF232654), Color(0xFF414681))))) {
        NightSky(Modifier.matchParentSize())
        Column(Modifier.padding(horizontal = 21.dp, vertical = 19.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("MONTHLY BALANCE", color = Color(0xFFD8DEF6), fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp, letterSpacing = 1.5.sp)
                IconButton(toggle) {
                    Symbol(if (hidden) Mark.Hidden else Mark.Eye, Color(0xFFD8DEF6), 19.dp,
                        if (hidden) "Show amounts" else "Hide amounts")
                }
            }
            AnimatedContent(summary.net, transitionSpec = {
                (slideInVertically { it / 4 } + fadeIn()).togetherWith(fadeOut(tween(100)))
            }, label = "Balance") { net ->
                Amount(net, Modifier.fillMaxWidth(.88f), Color.White, 38)
            }
            Spacer(Modifier.height(8.dp))
            Caption("Income minus expenses", color = Color(0xFFC1C8E7))
            Spacer(Modifier.height(23.dp))
            HorizontalDivider(color = Color.White.copy(alpha = .16f))
            Spacer(Modifier.height(17.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (incoming in listOf(true, false)) {
                    val tint = if (incoming) Mint else Peach
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(22.dp).clip(CircleShape).background(tint.copy(alpha = .15f)),
                                contentAlignment = Alignment.Center) {
                                Symbol(if (incoming) Mark.In else Mark.Out, tint, 15.dp)
                            }
                            Caption(if (incoming) "Income" else "Expenses", color = Color(0xFFE3E7F9))
                        }
                        Amount(if (incoming) summary.income else summary.expenses, color = tint, size = 19)
                    }
                }
            }
        }
    }
}

@Composable
private fun NightSky(modifier: Modifier) {
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(950, easing = FastOutSlowInEasing)) }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val r = size.minDimension * .133f
        val center = Offset(w * .824f, h * .248f - (1f - time.value) * r * .45f)
        drawCircle(Brush.radialGradient(listOf(Lilac.copy(alpha = .29f), Color.Transparent),
            center, r * 3.6f), r * 3.6f, center)
        repeat(8) { i ->
            val dy = i * h * .026f
            val path = Path().apply {
                moveTo(w * .24f, h * .88f + dy)
                cubicTo(w * .48f, h * .35f + dy, w * .84f, h * .93f + dy, w * 1.14f, h * .05f + dy)
            }
            drawPath(path, Lilac.copy(alpha = .105f), style = Stroke(.75.dp.toPx()))
        }
        val moon = Path().apply {
            moveTo(center.x, center.y - r)
            cubicTo(center.x - 1.55f * r, center.y - .9f * r, center.x - 1.18f * r, center.y + 1.34f * r,
                center.x + .27f * r, center.y + .94f * r)
            quadraticTo(center.x + .93f * r, center.y + .73f * r, center.x + r, center.y)
            cubicTo(center.x + .3f * r, center.y + 1.21f * r, center.x - 1.14f * r, center.y - .15f * r,
                center.x, center.y - r)
        }
        drawPath(moon, Brush.linearGradient(listOf(Mint, Lilac), center - Offset(r, r), center + Offset(r, r)))
        drawCircle(Color(0xFFFFD778), r * .215f, center + Offset(.43f * r, -.26f * r))
        listOf(-1.5f to -.56f, .62f to -1.12f, 1.47f to .55f, -1.14f to .99f).forEachIndexed { i, (x, y) ->
            val p = center + Offset(x * r, y * r)
            val len = r * if (i == 1) .13f else .074f
            drawLine(Color.White, p - Offset(len, 0f), p + Offset(len, 0f), 1.dp.toPx())
            drawLine(Color.White, p - Offset(0f, len), p + Offset(0f, len), 1.dp.toPx())
        }
    }
}

@Composable
fun BudgetMeter(limit: Budget, spent: Long, title: String, tint: Color) {
    val left = limit.remaining(spent)
    val accent = when {
        left < 0 -> colors.error
        limit.progress(spent) >= .85f -> colors.tertiary
        else -> tint
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Text("${limit.percent(spent)}% used", color = accent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
    Bar(limit.progress(spent), accent)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (LocalHidden.current) Caption("Amounts hidden")
        else {
            Caption("${money(spent)} of ${money(limit.cap)}", Modifier.weight(1f))
            Spacer(Modifier.width(6.dp))
            Text(money(abs(left)) + if (left < 0) " over" else " left", color = accent,
                fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.widthIn(max = 160.dp))
        }
    }
}
