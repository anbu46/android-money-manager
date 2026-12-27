package dev.nila.money

import dev.nila.money.data.Files
import dev.nila.money.domain.*
import dev.nila.money.reminders.nextAlarm
import org.junit.Assert.*
import org.junit.Test
import java.time.*

class LedgerTest {
    private val today = LocalDate.of(2024, 2, 24)
    private val month = YearMonth.from(today)
    private val demo = exampleLedger(today)

    @Test fun exactArithmetic() {
        assertEquals(1L, parsePaise("0.01"))
        assertEquals(19990L, parsePaise("199.9"))
        assertEquals(MAX_PAISE, parsePaise("999999999.99"))
        listOf("", "0", ".001", "-1", "0.00", "1.239", "1e6", "NaN", "1000000000").forEach {
            assertNull(it, parsePaise(it))
        }
        assertEquals("−₹1,23,45,678.05", money(-1234567805L))
        assertEquals("₹9,999", money(999900))
    }

    @Test fun totalsExcludeOtherMonths() {
        val snapshot = demo.summary(month)
        assertEquals(10, snapshot.entries.size)
        assertEquals(3920000L, snapshot.income)
        assertEquals(1813300L, snapshot.expenses)
        assertEquals(2106700L, snapshot.net)
        assertEquals(254500L, snapshot.spent("food"))
        assertTrue(demo.summary(month.plusMonths(1)).entries.isEmpty())
    }

    @Test fun budgetHandlesLeapDayAndOverspending() {
        val summary = demo.summary(month)
        assertEquals(786700L / 6, summary.dailyRoom(today))
        assertEquals(786700L, summary.dailyRoom(today.withDayOfMonth(29)))
        assertNull(summary.dailyRoom(today.plusMonths(1)))
        val shopping = summary.limits.first { it.category == "shopping" }
        assertEquals(-29900L, shopping.remaining(summary.spent("shopping")))
        assertEquals(1f, shopping.progress(249900), 0f)
        assertEquals(114, shopping.percent(249900))
    }

    @Test fun filtersCanBeCombined() {
        val query = Filters(query = "marINa", type = FlowType.EXPENSE, method = Method.UPI, category = "food")
        assertEquals("Lunch at Marina", demo.search(month, query).single().note)
        assertTrue(demo.search(month, query.copy(method = Method.CASH)).isEmpty())
        assertEquals(6, demo.search(month, Filters(category = "salary", allDates = true)).size)
        assertEquals("salary", demo.search(month, Filters(sort = Sort.LARGEST)).first().category)
        assertEquals("Lunch at Marina", demo.search(month, Filters(sort = Sort.SMALLEST)).first().note)
    }

    @Test fun jsonRoundTripPreservesTamilAndQuotes() {
        val entry = demo.entries.first().copy(note = "காபி, \"☕\" [₹] \\ café")
        val ledger = demo.copy(entries = listOf(entry))
        assertEquals(ledger, Files.read(Files.backup(ledger).byteInputStream()))
    }

    @Test fun csvIsQuotedAndDoesNotActivateFormulas() {
        val item = demo.entries.first().copy(note = "=SUM(1,2) \"test\"")
        val csv = Files.csv(demo.copy(entries = listOf(item)))
        assertTrue(csv.contains("\"'=SUM(1,2) \"\"test\"\"\""))
        assertTrue(csv.contains("295.00"))
    }

    @Test fun rejectCorruptOrInconsistentBackups() {
        val good = Files.backup(demo)
        val first = demo.entries.first()
        val bad = listOf("{}", "[[[[[[", good.replace("INR", "USD"),
            Files.backup(demo.copy(entries = listOf(first, first))),
            Files.backup(demo.copy(entries = listOf(first.copy(category = "missing")))),
            Files.backup(demo.copy(entries = listOf(first.copy(paise = 0)))),
            Files.backup(demo.copy(budgets = listOf(Budget(month, "salary", 10)))),
            Files.backup(demo.copy(categories = emptyList())))
        bad.forEach { assertTrue(runCatching { Files.decode(it) }.isFailure) }
    }

    @Test fun checkInUsesLocalTimeAndRollsToNextDay() {
        val now = ZonedDateTime.parse("2026-12-27T20:55:00+05:30[Asia/Kolkata]")
        val next = nextAlarm(now, 1260)
        assertEquals(21, next.hour)
        assertEquals(0, next.minute)
        assertEquals(next.plusDays(1), nextAlarm(next, 1260))
        val beforeDst = ZonedDateTime.parse("2025-03-08T23:15:00-05:00[America/New_York]")
        assertEquals(21, nextAlarm(beforeDst, 1260).hour)
    }
}
