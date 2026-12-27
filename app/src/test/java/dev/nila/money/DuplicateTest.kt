package dev.nila.money

import dev.nila.money.capture.Batch
import dev.nila.money.capture.Payment
import dev.nila.money.capture.PaymentText
import dev.nila.money.capture.Statement
import dev.nila.money.capture.review
import dev.nila.money.data.Files
import dev.nila.money.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class DuplicateTest {
    private val day = LocalDate.of(2026, 12, 27)
    private fun entry(id: String, paise: Long, ref: String, date: LocalDate = day) =
        Entry(id, paise, date, "food", Method.UPI, "Tea", 1L, Source.MANUAL, "", ref)

    @Test fun sameRefSameAmountIsDuplicate() {
        val data = Ledger(entries = listOf(
            entry("a", 5000, "123456789012"),
            entry("b", 5000, "123456789012", day.plusDays(1)),
            entry("c", 5000, "999888777666"),
            entry("d", 7000, "")
        ))
        val groups = data.duplicates()
        assertEquals(1, groups.size)
        assertEquals("123456789012", groups.single().ref)
        assertEquals(5000L, groups.single().paise)
        assertEquals(setOf("a", "b"), groups.single().entries.map { it.id }.toSet())
    }

    @Test fun sameRefDifferentAmountIsConflictNotDuplicate() {
        val data = Ledger(entries = listOf(
            entry("a", 5000, "123456789012"),
            entry("b", 6000, "123456789012")
        ))
        assertTrue(data.duplicates().isEmpty())
        assertEquals(1, data.refConflicts().size)
        assertEquals("123456789012", data.refConflicts().single().first)
    }

    @Test fun shortOrBlankRefsNeverMatch() {
        val data = Ledger(entries = listOf(
            entry("a", 5000, ""), entry("b", 5000, ""),
            entry("c", 5000, "123"), entry("d", 5000, "123")
        ))
        assertTrue(data.duplicates().isEmpty())
        assertTrue(data.duplicatesOf("", 5000).isEmpty())
        assertTrue(data.duplicatesOf("123", 5000).isEmpty())
    }

    @Test fun duplicatesOfExcludesSelfAndNormalizes() {
        val data = Ledger(entries = listOf(entry("a", 5000, "1234 5678-9012")))
        assertEquals(1, data.duplicatesOf("123456789012", 5000).size)
        assertTrue(data.duplicatesOf("123456789012", 5000, excludeId = "a").isEmpty())
        assertTrue(data.duplicatesOf("123456789012", 6000).isEmpty())
    }

    @Test fun searchMatchesReference() {
        val data = Ledger(entries = listOf(entry("a", 5000, "123456789012")))
        val found = data.search(java.time.YearMonth.from(day), Filters(query = "567890"))
        assertEquals(1, found.size)
    }

    @Test fun backupRoundTripsRefAndReadsV2() {
        val data = Ledger(entries = listOf(entry("a", 5000, "123456789012")))
        val restored = Files.decode(Files.backup(data))
        assertEquals("123456789012", restored.entries.single().ref)
        val v2 = Files.backup(data)
            .replace("\"version\":3", "\"version\":2")
            .replace(",\"ref\":\"123456789012\"", "")
        assertEquals("", Files.decode(v2).entries.single().ref)
        assertTrue(Files.csv(data).contains("Reference"))
        assertTrue(Files.csv(data).contains("123456789012"))
    }

    @Test fun smsCapturesReference() {
        val payment = PaymentText.sms("AD-HDFCBK",
            "Rs.500.00 debited from a/c XX1234 via UPI to Cafe. UPI Ref No 123456789012.",
            System.currentTimeMillis())
        assertNotNull(payment)
        assertEquals("123456789012", payment!!.ref)
        assertEquals("123456789012", payment.toEntry(Ledger()).ref)
    }

    @Test fun statementCapturesReference() {
        val csv = "Date,Particulars,Debit,Credit,Ref No\n" +
            "27-Dec-2026,UPI Cafe,500.00,,123456789012\n" +
            "27-Dec-2026,UPI/123456789013/Tea,200.00,,"
        val items = Statement.parse(csv, "HDFC").items
        assertEquals("123456789012", items[0].ref)
        assertEquals("123456789013", items[1].ref)
    }

    @Test fun importReviewFlagsSameRefSameAmount() {
        val existing = Ledger(entries = listOf(entry("a", 5000, "123456789012")))
        val incoming = Payment(FlowType.EXPENSE, 5000, day.plusDays(2), "Cafe", Method.UPI,
            "HDFC", Source.STATEMENT, "new1", ref = "123456789012")
        val review = Batch("Bank statement", listOf(incoming)).review(existing)
        assertTrue("new1" in review.possible)
        val fresh = Payment(FlowType.EXPENSE, 5000, day.plusDays(2), "Cafe", Method.UPI,
            "HDFC", Source.STATEMENT, "new2", ref = "555444333222")
        assertTrue(Batch("Bank statement", listOf(fresh)).review(existing).possible.isEmpty())
    }
}
