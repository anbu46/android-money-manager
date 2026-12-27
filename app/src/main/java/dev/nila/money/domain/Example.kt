package dev.nila.money.domain

import java.time.LocalDate
import java.time.YearMonth

/** A read-only illustration. Never inserted into the user's database. */
fun exampleLedger(today: LocalDate): Ledger {
    val month = YearMonth.from(today)
    val events = buildList {
        fun addEvent(offset: Long, day: Int, group: String, rupees: Long, label: String, method: Method) {
            val period = month.minusMonths(offset)
            val maxDay = if (offset == 0L) today.dayOfMonth else period.lengthOfMonth()
            add(Entry("demo_$size", rupees * 100, period.atDay(day.coerceIn(1, maxDay)),
                group, method, label, size.toLong()))
        }
        for (i in 5L downTo 1L) {
            addEvent(i, 1, "salary", 34000 - 1200 * (i % 3), "Monthly salary", Method.BANK)
            addEvent(i, 3, "home", 9500, "Rent", Method.BANK)
            addEvent(i, 12, "food", 3100 + 850 * (i % 3), "Groceries", Method.CARD)
            addEvent(i, 17, "travel", 1600 + 1100 * (i % 4), "Trip", Method.UPI)
            addEvent(i, 28, "bills", 2200 + 530 * (i % 3), "Utilities", Method.UPI)
        }
        addEvent(0, 1, "salary", 35000, "Monthly salary", Method.BANK)
        addEvent(0, 2, "home", 9500, "House rent", Method.BANK)
        addEvent(0, 4, "bills", 1249, "Broadband", Method.UPI)
        addEvent(0, 7, "food", 2250, "Groceries", Method.CARD)
        addEvent(0, 9, "shopping", 2499, "Running shoes", Method.CARD)
        addEvent(0, 10, "travel", 1200, "Fuel", Method.CARD)
        addEvent(0, 12, "fun", 640, "Movie night", Method.UPI)
        addEvent(0, today.dayOfMonth - 2, "freelance", 4200, "Design project", Method.BANK)
        addEvent(0, today.dayOfMonth - 1, "travel", 500, "Metro recharge", Method.UPI)
        addEvent(0, today.dayOfMonth, "food", 295, "Lunch at Marina", Method.UPI)
    }
    return Ledger(entries = events.sortedWith(newestFirst), budgets = listOf(
        Budget(month, OVERALL, 2600000),
        Budget(month, "food", 550000),
        Budget(month, "travel", 220000),
        Budget(month, "shopping", 220000),
        Budget(month, "bills", 160000)
    ))
}
