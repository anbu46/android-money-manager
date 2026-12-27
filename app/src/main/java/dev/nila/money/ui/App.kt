package dev.nila.money.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nila.money.MoneyModel
import dev.nila.money.R
import dev.nila.money.domain.*
import java.time.YearMonth

@Composable
fun NilaApp(model: MoneyModel) {
    val nav = model.nav
    val ledger = model.ledger
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model.notice) {
        model.notice?.let {
            snackbar.showSnackbar(it)
            model.clearNotice()
        }
    }
    model.error?.let { message ->
        AlertDialog(onDismissRequest = model::clearError, title = { Text("Something went wrong") },
            text = { Text(message) }, confirmButton = {
                TextButton(model::clearError) { Text("OK") }
            })
    }
    if (ledger == null) {
        Box(Modifier.fillMaxSize().background(colors.background), contentAlignment = Alignment.Center) {
            if (model.busy) CircularProgressIndicator()
            else Button(model::load) { Text("Try opening Nila again") }
        }
        return
    }
    val sample = remember(nav.today) { exampleLedger(nav.today) }
    val data = if (nav.sample) sample else ledger
    val monthly = remember(data, nav.month) { data.summary(nav.month) }

    BackHandler(nav.page != Page.HOME || nav.sample) {
        when {
            nav.page == Page.CAPTURE -> {
                if (model.review != null) model.discardReview() else nav.page = nav.previous
            }
            nav.page == Page.SETTINGS || nav.page == Page.DUPLICATES -> nav.page = nav.previous
            nav.page != Page.HOME -> nav.move(Page.HOME)
            else -> nav.setDemo(false)
        }
    }

    CompositionLocalProvider(LocalHidden provides model.hidden) {
        Scaffold(
            containerColor = colors.background,
            contentColor = colors.onBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = { if (nav.page != Page.SETTINGS && nav.page != Page.CAPTURE && nav.page != Page.DUPLICATES) Dock(nav) }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 660.dp).fillMaxSize()) {
                    Header(nav, model)
                    if (nav.sample) {
                        Row(Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(SmallShape)
                            .background(colors.secondaryContainer).clickable { nav.setDemo(false) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text("Sample month", Modifier.weight(1f), color = colors.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("Exit preview", color = colors.onSecondaryContainer, fontSize = 14.sp)
                            Symbol(Mark.Close, colors.onSecondaryContainer, 18.dp)
                        }
                    }
                    AnimatedContent(nav.page, modifier = Modifier.weight(1f), transitionSpec = {
                        val direction = if (targetState.ordinal > initialState.ordinal) 1 else -1
                        (fadeIn(tween(220)) + slideInHorizontally(spring(dampingRatio = .86f, stiffness = 340f)) { direction * it / 10 } +
                            scaleIn(spring(dampingRatio = .9f, stiffness = 340f), initialScale = .985f))
                            .togetherWith(fadeOut(tween(130)) + slideOutHorizontally(tween(170)) { -direction * it / 18 })
                    }, label = "Page") { page ->
                        when (page) {
                            Page.HOME -> Home(data, monthly, nav, model::toggleVisibility)
                            Page.HISTORY -> History(data, nav)
                            Page.REPORT -> Report(data, monthly, nav)
                            Page.PLAN -> Budgets(data, monthly, nav, model::copyLimits)
                            Page.CAPTURE -> CapturePage(model, ledger)
                            Page.SETTINGS -> Settings(model, ledger)
                            Page.DUPLICATES -> Duplicates(data, nav)
                        }
                    }
                }
                if (model.busy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (model.captureMessage.isNotBlank()) Surface(Modifier.align(Alignment.Center),
                        shape = SmallShape, shadowElevation = 8.dp) {
                        Text(model.captureMessage, Modifier.padding(18.dp))
                    }
                }
            }
        }
        nav.editor?.let { Editors(it, data, model) }
        if (nav.explainSample) {
            Confirm("Leave the preview?", "Sample entries are read-only. Your own ledger is unchanged.",
                "Open my ledger", { nav.explainSample = false }) { nav.setDemo(false) }
        }
        model.pending?.let { backup ->
            Confirm("Replace your ledger?",
                "This backup has ${backup.entries.size} transactions, ${backup.categories.size} categories and " +
                    "${backup.budgets.size} budgets. It will replace all current records. Export a backup first if you need them.",
                "Replace all", model::cancelRestore) {
                model.restore {
                    nav.setDemo(false)
                    backup.entries.firstOrNull()?.let { nav.month = YearMonth.from(it.date) }
                }
            }
        }
    }
}

@Composable
private fun Header(nav: Navigation, model: MoneyModel) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (nav.page == Page.SETTINGS || nav.page == Page.CAPTURE || nav.page == Page.DUPLICATES) {
            IconButton({ if (model.review != null) model.discardReview() else nav.page = nav.previous }) { Symbol(Mark.Left, label = "Back") }
            Text(nav.page.title, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            return@Row
        }
        if (nav.page == Page.HOME) {
            Spacer(Modifier.width(5.dp))
            Image(painterResource(R.drawable.nila_moon), null, Modifier.size(39.dp).clip(CircleShape))
            Spacer(Modifier.width(9.dp))
        }
        Text(if (nav.page == Page.HOME) "Nila" else nav.page.title, Modifier.weight(1f),
            fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.8).sp)
        Row(Modifier.clip(CircleShape).clickable { nav.edit(Editor.Month) }
            .heightIn(min = 48.dp).padding(horizontal = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Symbol(Mark.Calendar, muted, 17.dp)
            Spacer(Modifier.width(7.dp))
            Text(if (nav.page == Page.HISTORY && nav.filters.allDates) "All dates" else nav.month.format(monthFormat),
                fontWeight = FontWeight.Medium, fontSize = 14.sp)
        }
        if (!nav.sample) IconButton({ nav.move(Page.SETTINGS) }) { Symbol(Mark.Settings, label = "Settings") }
    }
}

@Composable
private fun Dock(nav: Navigation) {
    val haptic = LocalHapticFeedback.current
    val press = remember { MutableInteractionSource() }
    val pressing by press.collectIsPressedAsState()
    val size by animateFloatAsState(if (pressing) .91f else 1f, tween(115), label = "Add button")
    Surface(color = colors.surface, shape = if (isAmoled) androidx.compose.ui.graphics.RectangleShape
        else RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        shadowElevation = if (isAmoled) 0.dp else 8.dp) {
        if (isAmoled) HorizontalDivider(color = colors.outlineVariant)
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 6.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            @Composable
            fun RowScope.tab(page: Page) {
                val active = page == nav.page
                val color by animateColorAsState(if (active) colors.primary else muted, tween(165), label = "Tab tint")
                val focus by animateFloatAsState(if (active) 1f else 0f, tween(185), label = "Tab selection")
                Column(Modifier.weight(1f).clip(SmallShape)
                    .semantics { selected = active }.clickable(role = Role.Tab) { nav.move(page) }
                    .padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(46.dp, 30.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.matchParentSize().graphicsLayer {
                            alpha = focus
                            scaleX = .52f + .48f * focus
                        }.background(colors.primary.copy(alpha = .14f), CircleShape))
                        Box(Modifier.graphicsLayer { scaleX = 1f + .12f * focus; scaleY = 1f + .12f * focus }) {
                            Symbol(page.icon, color, 21.dp)
                        }
                    }
                    Text(page.title, fontSize = 11.sp, lineHeight = 16.sp, color = color, fontWeight = FontWeight.Medium)
                }
            }
            tab(Page.HOME)
            tab(Page.HISTORY)
            Box(Modifier.size(53.dp).graphicsLayer {
                scaleX = size
                scaleY = size
            }.clip(RoundedCornerShape(19.dp))
                .background(Brush.linearGradient(listOf(Mint, androidx.compose.ui.graphics.Color(0xFF8DDCD7))))
                .clickable(interactionSource = press, indication = LocalIndication.current, role = Role.Button) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    nav.edit(Editor.Transaction())
                }, contentAlignment = Alignment.Center) {
                Symbol(Mark.Plus, Night, 29.dp, "Add transaction")
            }
            tab(Page.REPORT)
            tab(Page.PLAN)
        }
    }
}
