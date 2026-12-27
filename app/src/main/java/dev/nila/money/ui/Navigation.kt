package dev.nila.money.ui

import androidx.compose.runtime.*
import dev.nila.money.domain.*
import java.time.LocalDate
import java.time.YearMonth

enum class Page(val title: String, val icon: Mark) {
    HOME("Home", Mark.Home), HISTORY("Activity", Mark.Ledger),
    REPORT("Insights", Mark.Chart), PLAN("Budgets", Mark.Plan), SETTINGS("Settings", Mark.Settings),
    CAPTURE("Quick entry", Mark.Scan), DUPLICATES("Duplicate check", Mark.Search)
}

sealed interface Editor {
    data class Transaction(val entry: Entry? = null, val draft: Boolean = false, val amounts: List<Long> = emptyList()) : Editor
    data class Limit(val budget: Budget? = null) : Editor
    data class Group(val category: Category? = null) : Editor
    data object Filter : Editor
    data object Month : Editor
}

/** Held by the activity's ViewModel so rotation preserves the open screen. */
class Navigation {
    var today by mutableStateOf(LocalDate.now())
    var month by mutableStateOf(YearMonth.from(today))
    var page by mutableStateOf(Page.HOME)
    var editor by mutableStateOf<Editor?>(null)
    var filters by mutableStateOf(Filters())
    var sample by mutableStateOf(false)
    var previous by mutableStateOf(Page.HOME)
    var explainSample by mutableStateOf(false)

    fun refresh(now: LocalDate) {
        if (now == today) return
        if (month == YearMonth.from(today) && editor == null) month = YearMonth.from(now)
        today = now
    }

    fun move(to: Page) {
        if (to == Page.SETTINGS || to == Page.CAPTURE || to == Page.DUPLICATES) previous = page
        if (to != Page.HISTORY && to != Page.SETTINGS) filters = Filters()
        page = to
    }

    fun activity(group: String? = null) {
        filters = Filters(category = group)
        page = Page.HISTORY
    }

    fun edit(value: Editor) {
        if (sample && value != Editor.Month && value != Editor.Filter) explainSample = true
        else editor = value
    }

    fun setDemo(enabled: Boolean) {
        sample = enabled
        explainSample = false
        month = YearMonth.from(today)
        filters = Filters()
        page = Page.HOME
        editor = null
    }
}
