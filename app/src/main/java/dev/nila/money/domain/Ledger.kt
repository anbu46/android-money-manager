package dev.nila.money.domain

import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

// Keeping both the event count and the value bounded also bounds signed sums in Long.
const val MAX_PAISE = 99_999_999_999L
const val MAX_ENTRIES = 25_000
const val MAX_BUDGETS = 5_000
const val MAX_CATEGORIES = 256
const val OVERALL = "*"
private val numeric = Regex("""[0-9]{1,9}(\.[0-9]{0,2})?""")
private val keyPattern = Regex("[a-zA-Z0-9_-]{1,64}")

fun parsePaise(input: String): Long? {
    val value = input.trim()
    if (!numeric.matches(value)) return null
    return BigDecimal(value).movePointRight(2).longValueExact().takeIf { it in 1..MAX_PAISE }
}

fun decimal(paise: Long): String = BigDecimal.valueOf(paise, 2).toPlainString()

fun money(paise: Long): String {
    val amount = abs(paise)
    val rupees = (amount / 100).toString()
    val digits = if (rupees.length <= 3) rupees else {
        val head = rupees.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        head + "," + rupees.takeLast(3)
    }
    val fraction = if (amount % 100L == 0L) "" else "." + (amount % 100).toString().padStart(2, '0')
    return (if (paise < 0) "−" else "") + "₹" + digits + fraction
}

val monthFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH)
val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
fun newKey() = UUID.randomUUID().toString()

enum class FlowType(val label: String) { EXPENSE("Expense"), INCOME("Income") }
enum class Source(val label: String) {
    MANUAL("Manual"), SMS("Bank SMS"), STATEMENT("Statement"), PHOTO("Receipt"), FINVU("Finvu")
}
enum class Method(val label: String) { UPI("UPI"), CASH("Cash"), CARD("Card"), BANK("Bank"), OTHER("Other") }
enum class ThemeChoice(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark"), AMOLED("AMOLED") }
enum class Glyph { FOOD, TRAVEL, BAG, HOUSE, BOLT, HEALTH, PLAY, BOOK, GIFT, CASE, COIN, TAG, HEART, STAR, COFFEE, CAR }

data class Category(
    val id: String,
    val name: String,
    val type: FlowType,
    val glyph: Glyph,
    val tint: Int
)

data class Entry(
    val id: String = newKey(),
    val paise: Long,
    val date: LocalDate,
    val category: String,
    val method: Method,
    val note: String,
    val created: Long = System.currentTimeMillis(),
    val source: Source = Source.MANUAL,
    val bank: String = "",
    /** UPI / UTR reference number, when known. Empty when not recorded. */
    val ref: String = ""
)

/** Canonical form used for duplicate matching: trimmed, upper-case, separators removed. */
fun normalizeRef(ref: String): String = ref.trim().uppercase(Locale.ROOT).replace(Regex("[\\s\\-_/]"), "")

/** A reference is only trusted for duplicate matching when it is long enough to be unique. */
fun usableRef(ref: String): Boolean = normalizeRef(ref).length >= 6

data class DuplicateGroup(val ref: String, val paise: Long, val entries: List<Entry>)

data class Budget(val month: YearMonth, val category: String, val cap: Long) {
    fun remaining(spent: Long) = cap - spent
    fun progress(spent: Long) = (spent.toDouble() / cap).coerceIn(0.0, 1.0).toFloat()
    fun percent(spent: Long) = (spent.toDouble() * 100 / cap).roundToInt()
}

val starterCategories = listOf(
    Category("food", "Food & dining", FlowType.EXPENSE, Glyph.FOOD, 1),
    Category("travel", "Travel", FlowType.EXPENSE, Glyph.TRAVEL, 2),
    Category("shopping", "Shopping", FlowType.EXPENSE, Glyph.BAG, 3),
    Category("home", "Rent & home", FlowType.EXPENSE, Glyph.HOUSE, 4),
    Category("bills", "Bills", FlowType.EXPENSE, Glyph.BOLT, 5),
    Category("health", "Health", FlowType.EXPENSE, Glyph.HEALTH, 6),
    Category("fun", "Leisure", FlowType.EXPENSE, Glyph.PLAY, 7),
    Category("education", "Education", FlowType.EXPENSE, Glyph.BOOK, 0),
    Category("misc", "Other", FlowType.EXPENSE, Glyph.TAG, 8),
    Category("salary", "Salary", FlowType.INCOME, Glyph.CASE, 0),
    Category("freelance", "Freelance", FlowType.INCOME, Glyph.STAR, 2),
    Category("gift", "Gifts", FlowType.INCOME, Glyph.GIFT, 3),
    Category("extra", "Other income", FlowType.INCOME, Glyph.COIN, 5)
)

enum class Sort(val label: String) { LATEST("Newest"), OLDEST("Oldest"), LARGEST("Highest"), SMALLEST("Lowest") }

data class Filters(
    val query: String = "",
    val type: FlowType? = null,
    val category: String? = null,
    val method: Method? = null,
    val allDates: Boolean = false,
    val source: Source? = null,
    val bank: String? = null,
    val sort: Sort = Sort.LATEST
)

data class Summary(
    val month: YearMonth,
    val entries: List<Entry>,
    val income: Long,
    val expenses: Long,
    val spending: Map<String, Long>,
    val limits: List<Budget>
) {
    val net get() = income - expenses
    val overall get() = limits.find { it.category == OVERALL }
    fun spent(id: String) = if (id == OVERALL) expenses else spending[id] ?: 0L
    fun dailyRoom(today: LocalDate): Long? {
        val available = overall?.remaining(expenses) ?: return null
        if (month < YearMonth.from(today)) return null
        val days = month.lengthOfMonth() - if (month == YearMonth.from(today)) today.dayOfMonth - 1 else 0
        return available.coerceAtLeast(0) / days
    }
}

data class Ledger(
    val categories: List<Category> = starterCategories,
    val entries: List<Entry> = emptyList(),
    val budgets: List<Budget> = emptyList()
) {
    val byId = categories.associateBy { it.id }
    private val byMonth = entries.groupBy { YearMonth.from(it.date) }
    fun category(entry: Entry) = byId.getValue(entry.category)
    fun isIncome(entry: Entry) = category(entry).type == FlowType.INCOME
    fun inUse(id: String) = entries.any { it.category == id } || budgets.any { it.category == id }

    fun summary(month: YearMonth): Summary {
        val records = byMonth[month].orEmpty()
        val (received, paid) = records.partition { isIncome(it) }
        return Summary(
            month, records,
            received.sumOf { it.paise }, paid.sumOf { it.paise },
            paid.groupingBy { it.category }.fold(0L) { sum, entry -> sum + entry.paise },
            budgets.filter { it.month == month }
        )
    }

    fun search(month: YearMonth, filters: Filters): List<Entry> {
        val query = filters.query.trim()
        val source = if (filters.allDates) entries else byMonth[month].orEmpty()
        val result = source.filter { entry ->
            val group = category(entry)
            (filters.type == null || group.type == filters.type) &&
                (filters.category == null || filters.category == group.id) &&
                (filters.source == null || filters.source == entry.source) &&
                (filters.bank == null || filters.bank == entry.bank) &&
                (filters.method == null || filters.method == entry.method) &&
                (query.isEmpty() || entry.note.contains(query, true) || group.name.contains(query, true) ||
                    entry.method.label.contains(query, true) || entry.bank.contains(query, true) ||
                    entry.source.label.contains(query, true) || entry.ref.contains(query, true) ||
                    decimal(entry.paise).contains(query))
        }
        return when (filters.sort) {
            Sort.LATEST -> result.sortedWith(newestFirst)
            Sort.OLDEST -> result.sortedWith(newestFirst.reversed())
            Sort.LARGEST -> result.sortedByDescending { it.paise }
            Sort.SMALLEST -> result.sortedBy { it.paise }
        }
    }

    /** Groups of entries sharing the same UPI/UTR reference AND the same amount. */
    fun duplicates(): List<DuplicateGroup> = entries
        .filter { usableRef(it.ref) }
        .groupBy { normalizeRef(it.ref) to it.paise }
        .filterValues { it.size > 1 }
        .map { (key, rows) -> DuplicateGroup(key.first, key.second, rows.sortedWith(newestFirst)) }
        .sortedWith(compareByDescending<DuplicateGroup> { it.entries.size }.thenByDescending { it.paise })

    /** Same reference reused with different amounts — worth a look, not always an error. */
    fun refConflicts(): List<Pair<String, List<Entry>>> = entries
        .filter { usableRef(it.ref) }
        .groupBy { normalizeRef(it.ref) }
        .filterValues { rows -> rows.map { it.paise }.distinct().size > 1 }
        .map { (ref, rows) -> ref to rows.sortedWith(newestFirst) }
        .sortedByDescending { it.second.size }

    /** Existing entries that duplicate [ref] + [paise], excluding [excludeId]. */
    fun duplicatesOf(ref: String, paise: Long, excludeId: String? = null): List<Entry> =
        if (!usableRef(ref)) emptyList()
        else entries.filter { it.id != excludeId && it.paise == paise && normalizeRef(it.ref) == normalizeRef(ref) }

    fun validate(): Ledger {
        require(categories.size in 2..MAX_CATEGORIES && byId.size == categories.size)
        require(FlowType.entries.all { type -> categories.any { it.type == type } })
        require(categories.distinctBy { it.type to it.name.lowercase(Locale.ROOT) }.size == categories.size)
        categories.forEach {
            require(keyPattern.matches(it.id) && it.name.length in 1..28 && it.tint in 0..8)
            require(it.name == it.name.trim() && it.name.none(Char::isISOControl))
        }
        require(entries.size <= MAX_ENTRIES && entries.distinctBy { it.id }.size == entries.size)
        entries.forEach {
            require(keyPattern.matches(it.id) && it.paise in 1..MAX_PAISE && it.category in byId)
            require(it.bank.length <= 40 && it.bank.none(Char::isISOControl))
            require(it.ref.length <= 64 && it.ref.none(Char::isISOControl))
            require(it.note.length <= 120 && it.note.none(Char::isISOControl))
            require(it.date.year in 1900..2200 && it.created >= 0)
        }
        require(budgets.size <= MAX_BUDGETS && budgets.distinctBy { it.month to it.category }.size == budgets.size)
        budgets.forEach {
            require(it.month.year in 1900..2200 && it.cap in 1..MAX_PAISE)
            require(it.category == OVERALL || byId[it.category]?.type == FlowType.EXPENSE)
        }
        return this
    }
}

val newestFirst = compareByDescending<Entry> { it.date }.thenByDescending { it.created }.thenBy { it.id }
