package dev.nila.money.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nila.money.MainActivity
import dev.nila.money.MoneyModel
import dev.nila.money.R
import dev.nila.money.capture.Review
import dev.nila.money.domain.*

@Composable
fun UnlockScreen(model: MoneyModel, unlock: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.safeDrawingPadding().padding(26.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.nila_moon), null, Modifier.size(96.dp).clip(CircleShape))
            Spacer(Modifier.height(18.dp))
            Text("Nila Money", fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Caption("Use your phone’s biometrics or screen lock.")
            Spacer(Modifier.height(26.dp))
            Primary("Unlock Nila", onClick = unlock)
            if (model.error != null) Caption("Check that your phone has a secure screen lock.")
        }
    }
}

@Composable
fun QuickActions(nav: Navigation) {
    val activity = LocalActivity.current as MainActivity
    Row(Modifier.fillMaxWidth().clip(CardShape).background(colors.surface)
        .border(1.dp, colors.outlineVariant, CardShape).padding(horizontal = 3.dp),
        verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun RowScope.shortcut(icon: Mark, label: String, color: Color, click: () -> Unit) {
            Column(Modifier.weight(1f).clip(SmallShape).clickable(role = Role.Button, onClick = click)
                .padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Symbol(icon, color, 24.dp)
                Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        shortcut(Mark.Camera, "Camera", colors.primary, activity::takePhoto)
        VerticalDivider(Modifier.height(26.dp))
        shortcut(Mark.Scan, "Image", colors.secondary, activity::choosePhoto)
        VerticalDivider(Modifier.height(26.dp))
        shortcut(Mark.Bank, "Bank & SMS", colors.tertiary) { nav.move(Page.CAPTURE) }
    }
}

@Composable
fun CapturePage(model: MoneyModel, data: Ledger) {
    val activity = LocalActivity.current as MainActivity
    val review = model.review
    if (review != null) {
        ReviewList(model, data, review)
        return
    }
    var consent by rememberSaveable { mutableStateOf("") }
    var showFinvu by rememberSaveable { mutableStateOf(false) }
    var paste by remember { mutableStateOf(false) }
    var body by remember { mutableStateOf("") }
    if (consent.isNotEmpty()) {
        val history = consent == "history"
        AlertDialog(onDismissRequest = { consent = "" },
            title = { Text(if (history) "Read existing SMS?" else "Record new payments automatically?") },
            text = {
                Text(if (history)
                    "Android grants access to your SMS inbox. Nila scans the chosen period on this phone for recognised bank alerts. You choose which entries to add. Raw messages are not saved. You can revoke access in Android Settings."
                else "Android delivers incoming SMS to Nila, even when closed. Nila saves detected payments from supported bank senders as entries on this phone. Other messages are discarded. Alerts may be missing or incorrect. Turn this off here at any time.")
            },
            confirmButton = { TextButton({ consent = ""; activity.askSms(history) }) { Text("Continue") } },
            dismissButton = { TextButton({ consent = "" }) { Text("Cancel") } })
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = gap) {
        item {
            val backdrop = if (isAmoled) Modifier.background(Color.Black).border(1.dp, colors.outlineVariant, CardShape)
                else Modifier.background(Brush.linearGradient(listOf(Night, Color(0xFF434984))))
            Column(Modifier.fillMaxWidth().clip(CardShape).then(backdrop).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Symbol(Mark.Scan, Mint, 30.dp)
                Text("Scan a receipt", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 22.sp)
                Caption("Review the amount and date from a bill or payment screenshot before saving.",
                    color = Color(0xFFDBDFFC))
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                    for (cam in listOf(true, false)) {
                        Button(if (cam) activity::takePhoto else activity::choosePhoto,
                            Modifier.weight(1f), enabled = !model.busy, shape = SmallShape,
                            colors = ButtonDefaults.buttonColors(containerColor = if (cam) Mint else Lilac, contentColor = Night)) {
                            Text(if (cam) "Camera" else "Gallery")
                        }
                    }
                }
            }
        }
        item {
            Panel {
                Option(Mark.Bank, "Account Aggregator",
                    if (showFinvu) "Hide options" else "RBI-regulated consent managers · Finvu import",
                    colors.secondary) { showFinvu = !showFinvu }
                AnimatedVisibility(visible = showFinvu) {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Caption("An Account Aggregator (AA) is an RBI-regulated consent manager. " +
                            "It shares your bank data with an app only after you approve a consent, " +
                            "and you can pause or revoke that consent at any time. The AA itself " +
                            "cannot read or store your financial data.")
                        Caption("Nila is not a licensed Financial Information User, so it cannot pull " +
                            "live bank data through an AA — no app can do that without a licence and " +
                            "a secure backend. Nila will never ask for your bank password, PIN or OTP. " +
                            "Instead, manage consents directly with an AA below, and import a data " +
                            "file here when your provider gives you one. Imported entries stay on this phone.")
                        Caption("Consent managers (official sites)")
                        for ((name, url) in listOf(
                            "Finvu" to "https://aaweb.finvu.in/",
                            "OneMoney" to "https://www.onemoney.in/",
                            "CAMSfinserv" to "https://www.camsfinserv.com/homepage",
                            "NADL" to "https://www.nadl.co.in/"
                        )) {
                            OutlinedButton({ activity.openLink(url) },
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Text("Open $name")
                            }
                        }
                        Caption("Import into Nila")
                        Caption("If your provider supplied a Finvu FIFetch JSON file, review its INR deposits and withdrawals here. Only import records you may save.")
                        Primary("Choose Finvu JSON", !model.busy, activity::chooseFinvu)
                    }
                }
            }
        }
        item {
            Panel {
                Row(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Token(Mark.Sms, colors.primary)
                    Column(Modifier.weight(1f)) {
                        Text("Auto-record SMS", fontWeight = FontWeight.SemiBold)
                        Caption(if (model.auto) "Listening for new bank alerts" else "Off · optional")
                    }
                    Switch(model.auto, {
                        if (it) consent = "auto" else model.automatic(false)
                    }, enabled = !model.busy)
                }
                Caption("Supports selected senders from Axis, SBI, HDFC, ICICI, Canara, IDFC FIRST and more. Check entries against your statement.",
                    Modifier.padding(horizontal = 16.dp))
                HorizontalDivider(Modifier.padding(top = 16.dp), color = colors.outlineVariant)
                if (!paste) {
                    Option(Mark.Edit, "Paste an alert", "No SMS access needed", colors.secondary) { paste = true }
                } else {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Caption("Paste a completed INR payment only. Leave out OTPs and PINs.")
                        OutlinedTextField(body, { body = it.take(2500) }, Modifier.fillMaxWidth(),
                            minLines = 2, maxLines = 5, label = { Text("Bank message") })
                        Row(Modifier.fillMaxWidth(), Arrangement.End, Alignment.CenterVertically) {
                            TextButton({ body = ""; paste = false }) { Text("Cancel") }
                            Button({ model.paste(body); body = ""; paste = false }, enabled = body.isNotBlank()) {
                                Text("Review")
                            }
                        }
                    }
                }
            }
        }
        item {
            Panel {
                Column(Modifier.padding(16.dp), verticalArrangement = gap) {
                    Text("Earlier bank SMS", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    Rail {
                        for (days in listOf(30, 90, 365, 0)) {
                            Choice(if (days == 0) "All" else "$days days", model.historyDays == days) {
                                model.historyDays = days
                            }
                        }
                    }
                    Primary("Review bank SMS", !model.busy) { consent = "history" }
                }
            }
        }
        item {
            Panel {
                Column(Modifier.padding(16.dp), verticalArrangement = gap) {
                    Text("Import a bank statement", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    Caption("Choose a CSV with date, description and debit/credit columns or amount plus type. Repeat for each bank. Use the same label each time.")
                    OutlinedTextField(model.bankLabel, {
                        if (it.length <= 40 && it.none(Char::isISOControl)) model.bankLabel = it
                    }, Modifier.fillMaxWidth(), singleLine = true, shape = SmallShape,
                        label = { Text("Bank label, e.g. Axis Bank") })
                    Primary("Choose CSV", !model.busy && model.bankLabel.isNotBlank()) { activity.chooseStatement() }
                }
            }
        }
        if (data.entries.any { it.bank.isNotBlank() }) item {
            Heading("Banks in this ledger")
            Panel {
                data.entries.filter { it.bank.isNotBlank() }.groupBy { it.bank }.forEach { (bank, rows) ->
                    Option(Mark.Bank, bank, "${rows.size} entries · all dates") {
                        model.nav.filters = Filters(bank = bank, allDates = true)
                        model.nav.move(Page.HISTORY)
                    }
                }
            }
        }
        item { Caption("Nila uses local imports. It has no direct access to your bank accounts. Never enter bank passwords or verification codes.") }
    }
}

@Composable
private fun ReviewList(model: MoneyModel, data: Ledger, review: Review) {
    BackHandler { if (!model.busy) model.discardReview() }
    val picked = remember(review) {
        mutableStateMapOf<String, Boolean>().apply {
            for (entry in review.rows) this[entry.id] = entry.id !in review.possible
        }
    }
    val rows = review.rows.filter { picked[it.id] == true }
    val balance = rows.sumOf { if (data.isIncome(it)) it.paise else -it.paise }
    val space = MAX_ENTRIES - data.entries.size
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Heading(review.title, "Cancel") { if (!model.busy) model.discardReview() }
        Caption("${review.rows.size} candidates · ${review.repeats} repeats removed · ${review.skipped} skipped")
        if (review.possible.isNotEmpty()) Caption("Same day, amount and direction. Check possible duplicates before including them.", color = colors.tertiary)
        if (review.rows.isEmpty()) {
            Blank(Mark.Check, "No new entries", "All matching records are already in your ledger. Try another period or file.", "Go back", model::discardReview)
            return@Column
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Amount(balance, Modifier.weight(1f), colors.primary, 19)
            TextButton({ review.rows.forEach { picked[it.id] = false } }) { Text("Clear") }
            TextButton({ review.rows.forEach { picked[it.id] = it.id !in review.possible } }) { Text("Select new") }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(review.rows, key = { it.id }) { row ->
                val change = { picked[row.id] = picked[row.id] != true }
                Panel {
                    Row(Modifier.fillMaxWidth().clickable { change() }.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(picked[row.id] == true, onCheckedChange = { change() })
                        Column(Modifier.weight(1f)) {
                            Text(row.note, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                            Caption(row.date.format(dateFormat) + " · " + row.bank)
                            Caption(data.category(row).name)
                            if (row.id in review.possible) Caption("Possible duplicate", color = colors.tertiary)
                        }
                        val income = data.isIncome(row)
                        Amount(row.paise, Modifier.widthIn(max = 125.dp), if (income) colors.primary else colors.onSurface,
                            15, if (income) "+" else "−")
                    }
                }
            }
        }
        if (rows.size > space) Caption("Only $space entry slots left.", color = colors.error)
        Primary("Add selected (${rows.size})", !model.busy && rows.size in 1..space) { model.accept(rows) }
        Spacer(Modifier.height(9.dp))
    }
}
