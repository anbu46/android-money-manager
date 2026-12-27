package dev.nila.money.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nila.money.MoneyModel
import dev.nila.money.domain.*
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Editors(editor: Editor, data: Ledger, model: MoneyModel) {
    val nav = model.nav
    val title = when (editor) {
        is Editor.Transaction -> if (editor.entry == null) "New transaction" else "Edit transaction"
        is Editor.Limit -> if ((editor.budget?.cap ?: 0L) > 0) "Edit budget" else "New budget"
        is Editor.Group -> if (editor.category == null) "New category" else "Edit category"
        Editor.Month -> "Choose a month"
        Editor.Filter -> "Filter activity"
    }
    val close = { nav.editor = null }
    ModalBottomSheet(
        onDismissRequest = { if (!model.busy) close() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface, contentColor = colors.onSurface
    ) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp), verticalArrangement = gap) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 23.sp)
                IconButton(close, enabled = !model.busy) { Symbol(Mark.Close, label = "Close") }
            }
            when (editor) {
                is Editor.Transaction -> TransactionForm(editor.entry, data, model, close)
                is Editor.Limit -> LimitForm(editor.budget, data, model, close)
                is Editor.Group -> CategoryForm(editor.category, data, model, close)
                Editor.Month -> Months(nav, close)
                Editor.Filter -> FilterForm(data, nav, close)
            }
        }
    }
}

@Composable
private fun AmountInput(amount: String, change: (String) -> Unit) {
    OutlinedTextField(amount, { next ->
        val normalized = next.replace(',', '.')
        if (normalized.matches(Regex("""[0-9]{0,9}(\.[0-9]{0,2})?"""))) {
            change(if (normalized.startsWith(".")) "0$normalized" else normalized)
        }
    }, Modifier.fillMaxWidth(), shape = SmallShape, singleLine = true,
        label = { Text("Amount") }, prefix = { Text("₹  ", fontSize = 24.sp) },
        placeholder = { Text("0.00", fontSize = 25.sp) },
        textStyle = LocalTextStyle.current.copy(fontSize = 28.sp, fontWeight = FontWeight.SemiBold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
private fun TransactionForm(entry: Entry?, data: Ledger, model: MoneyModel, close: () -> Unit) {
    val nav = model.nav
    val context = LocalContext.current
    var amount by rememberSaveable { mutableStateOf(entry?.let { decimal(it.paise) } ?: "") }
    var group by rememberSaveable { mutableStateOf(entry?.category ?: data.categories.first { it.type == FlowType.EXPENSE }.id) }
    var method by rememberSaveable { mutableStateOf(entry?.method ?: Method.UPI) }
    var note by rememberSaveable { mutableStateOf(entry?.note.orEmpty()) }
    val defaultDate = when {
        entry != null -> entry.date
        nav.filters.allDates || nav.month == YearMonth.from(nav.today) -> nav.today
        else -> nav.month.atDay(1)
    }
    var day by rememberSaveable { mutableStateOf(defaultDate.toEpochDay()) }
    val date = LocalDate.ofEpochDay(day)
    val type = data.byId.getValue(group).type
    Rail {
        FlowType.entries.forEach { flow ->
            Choice(flow.label, type == flow, if (flow == FlowType.INCOME) colors.primary else colors.tertiary) {
                if (type != flow) group = data.categories.first { it.type == flow }.id
            }
        }
    }
    AmountInput(amount) { amount = it }
    OutlinedTextField(note, { if (it.length <= 120 && it.none(Char::isISOControl)) note = it },
        Modifier.fillMaxWidth(), singleLine = true, shape = SmallShape,
        label = { Text("Note or merchant (optional)") },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
    Caption("Category")
    GroupChoices(data.categories.filter { it.type == type }, group) { group = it }
    Caption("Payment method")
    Rail { Method.entries.forEach { Choice(it.label, it == method) { method = it } } }
    OutlinedButton({
        val zone = ZoneId.systemDefault()
        val dialog = DatePickerDialog(context, { _, y, m, d -> day = LocalDate.of(y, m + 1, d).toEpochDay() },
            date.year, date.monthValue - 1, date.dayOfMonth)
        dialog.datePicker.minDate = LocalDate.of(1900, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        dialog.datePicker.maxDate = LocalDate.of(2200, 12, 31).atStartOfDay(zone).toInstant().toEpochMilli()
        dialog.show()
    }, Modifier.fillMaxWidth().heightIn(min = 50.dp), shape = SmallShape) {
        Symbol(Mark.Calendar)
        Spacer(Modifier.width(10.dp))
        Text(date.format(dateFormat))
    }
    val paise = parsePaise(amount)
    val full = entry == null && data.entries.size >= MAX_ENTRIES
    if (full) Caption("The ledger is full. Back up your data before removing old entries.", color = colors.error)
    Primary("Save transaction", !full && paise != null && !model.busy) {
        if (paise != null) {
            val item = entry?.copy(paise = paise, date = date, category = group, method = method, note = note.trim())
                ?: Entry(paise = paise, date = date, category = group, method = method, note = note.trim())
            model.save(item) {
                nav.month = YearMonth.from(date)
                nav.filters = Filters()
                close()
            }
        }
    }
    if (entry != null) DeleteAction("transaction") { model.remove(entry, close) }
}

@Composable
private fun LimitForm(original: Budget?, data: Ledger, model: MoneyModel, close: () -> Unit) {
    val month = model.nav.month
    val limits = data.budgets.filter { it.month == month }
    var group by rememberSaveable { mutableStateOf(original?.category ?: OVERALL) }
    val previous = limits.find { it.category == group }
    var amount by rememberSaveable(group) { mutableStateOf(previous?.let { decimal(it.cap) }.orEmpty()) }
    Caption(month.format(monthFormat))
    if (original == null || original.cap == 0L) {
        val choices = data.categories.filter { it.type == FlowType.EXPENSE && limits.none { b -> b.category == it.id } }
        if (limits.none { it.category == OVERALL }) Choice("All expenses", group == OVERALL) { group = OVERALL }
        if (choices.isNotEmpty()) GroupChoices(choices, group) { group = it }
    } else {
        Text(data.byId[group]?.name ?: "All expenses", fontSize = 18.sp)
    }
    AmountInput(amount) { amount = it }
    val cap = parsePaise(amount)
    val full = previous == null && data.budgets.size >= MAX_BUDGETS
    if (full) Caption("Budget limit reached. Remove an older budget to add another.")
    Primary("Save budget", cap != null && !model.busy && !full) {
        if (cap != null) model.save(Budget(month, group, cap), close)
    }
    if (previous != null) DeleteAction("budget") { model.remove(previous, close) }
}

@Composable
private fun GroupChoices(groups: List<Category>, current: String?, onPick: (String) -> Unit) {
    val scroll = rememberScrollState()
    val selected = groups.firstOrNull { it.id == current }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(scroll), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            for (group in groups) {
                val active = group.id == current
                val color = tint(group.tint)
                val border = if (active) Modifier.border(1.5.dp, color, SmallShape) else Modifier
                Row(Modifier.clip(SmallShape).then(border).background(color.copy(alpha = if (active) .16f else .07f))
                    .semantics { this.selected = active }.clickable { onPick(group.id) }
                    .padding(horizontal = 13.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Symbol(group.glyph.mark(), color, 19.dp)
                    Text(group.name, color = if (active) color else colors.onSurface, fontSize = 14.sp)
                }
            }
        }
        if (selected != null) Caption("Selected · ${selected.name}")
    }
}

@Composable
private fun CategoryForm(original: Category?, data: Ledger, model: MoneyModel, close: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(original?.name.orEmpty()) }
    var type by rememberSaveable { mutableStateOf(original?.type ?: FlowType.EXPENSE) }
    var glyph by rememberSaveable { mutableStateOf(original?.glyph ?: Glyph.TAG) }
    var color by rememberSaveable { mutableIntStateOf(original?.tint ?: 0) }
    if (original == null) Rail {
        FlowType.entries.forEach { Choice(it.label, it == type) { type = it } }
    } else Caption(type.label + " category")
    OutlinedTextField(name, { if (it.length <= 28 && it.none(Char::isISOControl)) name = it },
        Modifier.fillMaxWidth(), singleLine = true, shape = SmallShape, label = { Text("Category name") })
    Caption("Icon")
    Rail {
        Glyph.entries.forEach { icon ->
            Box(Modifier.size(49.dp).clip(SmallShape)
                .background(if (glyph == icon) colors.primaryContainer else colors.surfaceVariant)
                .semantics { selected = glyph == icon }.clickable { glyph = icon }, contentAlignment = Alignment.Center) {
                Symbol(icon.mark(), if (glyph == icon) colors.primary else muted, 23.dp, icon.name.lowercase())
            }
        }
    }
    Caption("Colour")
    Rail {
        val names = listOf("Mint", "Apricot", "Blue", "Lilac", "Gold", "Teal", "Pink", "Green", "Slate")
        names.forEachIndexed { index, label ->
            Box(Modifier.size(46.dp).clip(CircleShape).background(tint(index).copy(alpha = .20f))
                .semantics { selected = color == index; contentDescription = label }.clickable { color = index },
                contentAlignment = Alignment.Center) {
                if (color == index) Symbol(Mark.Check, tint(index))
                else Box(Modifier.size(17.dp).clip(CircleShape).background(tint(index)))
            }
        }
    }
    val duplicate = data.categories.any { it.id != original?.id && it.type == type && it.name.equals(name.trim(), true) }
    if (duplicate) Caption("This category already exists.", color = colors.error)
    Primary("Save category", name.isNotBlank() && !duplicate && !model.busy) {
        model.save(Category(original?.id ?: newKey(), name.trim(), type, glyph, color), close)
    }
    if (original != null) {
        when {
            data.inUse(original.id) -> Caption("Remove associated transactions and budgets before deleting this category.")
            data.categories.count { it.type == type } == 1 -> Caption("Keep at least one category of each type.")
            else -> DeleteAction("category") {
                model.remove(original) {
                    model.nav.filters = Filters()
                    close()
                }
            }
        }
    }
}

@Composable
private fun DeleteAction(noun: String, delete: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    TextButton({ confirm = true }, Modifier.fillMaxWidth()) {
        Symbol(Mark.Trash, colors.error, 18.dp)
        Spacer(Modifier.width(8.dp))
        Text("Delete $noun", color = colors.error)
    }
    if (confirm) Confirm("Delete $noun?", "This action cannot be undone.", "Delete", { confirm = false }) {
        confirm = false
        delete()
    }
}

@Composable
private fun FilterForm(data: Ledger, nav: Navigation, close: () -> Unit) {
    var filters by remember { mutableStateOf(nav.filters) }
    Caption("Dates")
    Rail {
        Choice(nav.month.format(monthFormat), !filters.allDates) { filters = filters.copy(allDates = false) }
        Choice("All dates", filters.allDates) { filters = filters.copy(allDates = true) }
    }
    Caption("Category")
    Choice("Any category", filters.category == null) { filters = filters.copy(category = null) }
    GroupChoices(data.categories.filter { filters.type == null || it.type == filters.type }, filters.category) {
        filters = filters.copy(category = it)
    }
    Caption("Payment method")
    Rail {
        Choice("Any", filters.method == null) { filters = filters.copy(method = null) }
        Method.entries.forEach { Choice(it.label, filters.method == it) { filters = filters.copy(method = it) } }
    }
    Caption("Sort by")
    Rail { Sort.entries.forEach { Choice(it.label, filters.sort == it) { filters = filters.copy(sort = it) } } }
    Primary("Apply filters") { nav.filters = filters; close() }
    TextButton({ nav.filters = Filters(); close() }) { Text("Reset filters") }
}

@Composable
private fun Months(nav: Navigation, close: () -> Unit) {
    var year by rememberSaveable { mutableIntStateOf(nav.month.year) }
    fun choose(month: YearMonth) {
        nav.month = month
        nav.filters = nav.filters.copy(allDates = false)
        close()
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        IconButton({ year-- }, enabled = year > 1900) { Symbol(Mark.Left, label = "Previous year") }
        Text(year.toString(), fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
        IconButton({ year++ }, enabled = year < 2200) { Symbol(Mark.Right, label = "Next year") }
    }
    for (row in Month.entries.chunked(3)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            for (month in row) {
                val value = YearMonth.of(year, month)
                Choice(month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), nav.month == value) { choose(value) }
            }
        }
    }
    Primary("This month") { choose(YearMonth.from(nav.today)) }
}
