package dev.nila.money

import dev.nila.money.capture.Finvu
import dev.nila.money.capture.review
import dev.nila.money.data.Files
import dev.nila.money.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FinvuTest {
    private val sample = """{"body":[{"fipId":"SAMPLE","fipName":"Demo Bank","fiObjects":[
        {"maskedAccNumber":"XX8134","linkedAccRef":"ref-private","type":"DEPOSIT",
         "Summary":{"currency":"INR","currentBalance":"520.70"},"Profile":{"name":"Hidden Name"},
         "Transactions":{"Transaction":[
          {"type":"DEBIT","amount":32.75,"txnId":"id-a","mode":"UPI","narration":"Cafe 12345678910",
           "transactionTimestamp":"2026-12-20T21:01:55.000+0000"},
          {"type":"CREDIT","amount":"450.50","txnId":"id-b","valueDate":"2026-12-22","narration":"Salary"},
          {"type":"CREDIT","amount":10,"txnId":"id-c","valueDate":"2026-12-18","status":"PENDING"}
        ]}}
    ]}]}"""

    @Test fun depositReviewAndRoundTrip() {
        val batch = Finvu.read(sample.byteInputStream())
        val review = batch.review(Ledger())
        assertEquals(1, review.skipped)
        assertEquals(2, review.rows.size)
        val first = review.rows.first()
        assertEquals(3275L, first.paise)
        assertEquals(LocalDate.of(2026, 12, 21), first.date)
        assertEquals(Method.UPI, first.method)
        assertEquals("Demo Bank ··8134", first.bank)
        assertEquals("salary", review.rows.last().category)
        val data = Ledger(entries = review.rows.sortedWith(newestFirst))
        assertEquals(41775L, data.summary(YearMonth.of(2026, 12)).net)
        val exported = Files.backup(data)
        listOf("ref-private", "Hidden Name", "12345678910", "520.70", "id-a").forEach {
            assertFalse(exported.contains(it))
        }
        assertEquals(data, Files.decode(exported))
        assertEquals(2, data.search(YearMonth.of(2026, 12), Filters(source = Source.FINVU)).size)
    }

    @Test fun accountIdentityAndRepeats() {
        val data = Ledger(entries = Finvu.parse(sample).review(Ledger()).rows)
        assertEquals(2, Finvu.parse(sample).review(data).repeats)
        val fresh = Finvu.parse(sample.replace("ref-private", "another")).review(data)
        assertEquals(2, fresh.rows.size)
        assertEquals(2, fresh.possible.size)
    }

    @Test fun rejectsOtherCurrenciesConsentReceiptsAndInvalidInput() {
        for (raw in listOf(sample.replace("INR","EUR"), sample.replace("DEPOSIT","EQUITIES"),
            """{"body":{"consentId":"only"}}""", "[]", "[".repeat(10000))) {
            assertTrue(runCatching { Finvu.parse(raw) }.isFailure)
        }
    }

    @Test fun rejectsAmbiguousRows() {
        val input = sample.replace("32.75", "32.751").replace("2026-12-22", "2026-02-30")
        assertTrue(runCatching { Finvu.parse(input) }.isFailure)
        assertEquals(2, Finvu.parse(sample.replace("DEBIT", "UNKNOWN")).skipped)
    }
}
