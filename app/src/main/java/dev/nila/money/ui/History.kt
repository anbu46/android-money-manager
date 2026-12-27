package dev.nila.money.ui

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import dev.nila.money.domain.*

@Composable
fun History(data: Ledger, nav: Navigation) {
    val filter = nav.filters
    val focus = LocalFocusManager.current
    val results = remember(data, nav.month, filter) { data.search(nav.month, filter) }
    val selected = filter.category?.let { data.byId[it]?.name }
    val full = filter.bank != null || filter.source != null || filter.method != null || selected != null || filter.sort != Sort.LATEST || filter.allDates
    val net = remember(results) { results.sumOf { if (data.isIncome(it)) it.paise else -it.paise } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            OutlinedTextField(filter.query, { nav.filters = filter.copy(query = it.take(120)) },
                Modifier.fillMaxWidth(), singleLine = true, shape = SmallShape,
                placeholder = { Text("Search note, bank, amount or UPI reference") },
                leadingIcon = { Symbol(Mark.Search, muted) },
                trailingIcon = {
                    if (filter.query.isNotEmpty()) IconButton({ nav.filters = filter.copy(query = "") }) {
                        Symbol(Mark.Close, label = "Clear search")
                    }
                })
        }
        item {
            Rail {
                Choice(if (full) "Filters •" else "Filters", full, colors.secondary) {
                    focus.clearFocus()
                    nav.edit(Editor.Filter)
                }
                Choice("All", filter.type == null) { nav.filters = filter.copy(type = null, category = null) }
                for (type in FlowType.entries) {
                    Choice(type.label, filter.type == type) { nav.filters = filter.copy(type = type, category = null) }
                }
                val dupes = remember(data) { data.duplicates().size }
                if (dupes > 0) Choice("Duplicates · $dupes", false, colors.tertiary) {
                    focus.clearFocus()
                    nav.move(Page.DUPLICATES)
                }
            }
        }
        if (full) item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Caption(listOfNotNull(selected, filter.method?.label, filter.source?.label, filter.bank, filter.sort.label,
                    if (filter.allDates) "All dates" else null).joinToString(" · "), Modifier.weight(1f))
                TextButton({ nav.filters = Filters() }) { Text("Reset") }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Caption("${results.size} " + if (results.size == 1) "result" else "results", Modifier.weight(1f))
                Caption("Net   ")
                Amount(net)
            }
        }
        if (results.isEmpty()) item {
            Blank(Mark.Search, "No matches", "Adjust the search, check all dates or add a transaction.",
                "Search all dates") { nav.filters = Filters(allDates = true) }
        }
        items(results.withIndex().toList(), key = { it.value.id }) { (index, entry) ->
            Panel(Modifier.entrance(index)
                .animateItem(fadeInSpec = tween(150), placementSpec = tween(190), fadeOutSpec = tween(90))) {
                EventRow(data, entry) { nav.edit(Editor.Transaction(entry)) }
            }
        }
    }
}
