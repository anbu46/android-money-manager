package dev.nila.money.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nila.money.domain.*

/**
 * Duplicate check: entries that share the same UPI / UTR reference and the
 * same amount are almost always the same payment recorded twice.
 */
@Composable
fun Duplicates(data: Ledger, nav: Navigation) {
    val groups = remember(data) { data.duplicates() }
    val conflicts = remember(data) { data.refConflicts() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = gap) {
        item {
            Caption("Nila compares the UPI / UTR reference number with the amount. " +
                "The same reference and the same amount usually means one payment was recorded twice. " +
                "Tap an entry to open it, then delete the extra copy if needed.")
        }
        if (groups.isEmpty() && conflicts.isEmpty()) {
            item {
                Blank(Mark.Check, "No duplicates found",
                    "No two entries share a UPI / UTR reference. Add the reference number when you " +
                        "record a payment and Nila will keep checking for you.")
            }
        }
        if (groups.isNotEmpty()) {
            item { Heading("Same reference · same amount") }
            items(groups, key = { it.ref + it.paise }) { group ->
                Panel {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("${group.entries.size} entries · ${money(group.paise)} each",
                            fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = colors.tertiary)
                        Caption("UPI / UTR ${group.ref}")
                    }
                    group.entries.forEachIndexed { i, entry ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp), color = colors.outlineVariant)
                        EventRow(data, entry) { nav.edit(Editor.Transaction(entry)) }
                    }
                }
            }
        }
        if (conflicts.isNotEmpty()) {
            item { Heading("Same reference · different amounts") }
            item { Caption("One reference should normally belong to one payment. Check these entries.") }
            items(conflicts, key = { it.first }) { (ref, rows) ->
                Panel {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("${rows.size} entries · amounts differ",
                            fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Caption("UPI / UTR $ref")
                    }
                    rows.forEachIndexed { i, entry ->
                        if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp), color = colors.outlineVariant)
                        EventRow(data, entry) { nav.edit(Editor.Transaction(entry)) }
                    }
                }
            }
        }
    }
}
