package app.hisn.android.nativeshell

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class OfferPresentationTest {
    private fun offer(plan: PlusPlan, days: Int, gift: Boolean = false, currency: String = "EUR", price: Long = 120_000_000) =
        PlusOffer(plan, "test", days, Any(), price, currency, gift)

    @Test fun onlyPromisedPeriodsGetSpecialLabels() {
        for (plan in PlusPlan.values()) for (days in listOf(0, 1, 3, 7, 14, 28, 30, 31)) {
            for (gift in listOf(false, true)) {
                val item = offer(plan, days, gift)
                assertEquals(plan == PlusPlan.WEEKLY && days == 7, item.isTrialWeek)
                assertEquals(gift && days == 30, item.isMonthGift)
            }
        }
    }

    @Test fun trialRemindersMatchAlarmAcrossCalendarBoundaries() {
        for (date in listOf(LocalDate.of(2028, 2, 28), LocalDate.of(2026, 12, 31))) {
            for (days in 0..2) assertNull(trialReminderDate(date, days))
            assertEquals(date.plusDays(1), trialReminderDate(date, 3))
            assertEquals(date.plusDays(4), trialReminderDate(date, 7))
            assertEquals(date.plusDays(27), trialReminderDate(date, 30))
        }
    }

    @Test fun savingsRequireMatchingCurrenciesAndABetterPrice() {
        val year = offer(PlusPlan.YEARLY, 0)
        val month = offer(PlusPlan.MONTHLY, 0, price = 20_000_000)
        assertEquals(50, savingAgainst(year, month))
        assertNull(savingAgainst(year, offer(PlusPlan.MONTHLY, 0, currency = "USD", price = 20_000_000)))
        assertNull(savingAgainst(year, offer(PlusPlan.MONTHLY, 0, price = 5_000_000)))
        assertNull(savingAgainst(year, null))
        assertNull(savingAgainst(year, year))
    }

    @Test fun incompleteCatalogueNeverInventsAPlan() {
        val items = PlusPlan.values().map { offer(it, 0) }
        for (arm in PlusTest.Plans.values()) for (mask in 0..15) {
            val available = items.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
            val pair = pairOffers(available, arm)
            assertEquals(available.isEmpty(), pair.offers.isEmpty())
            assertTrue(available.containsAll(pair.offers))
            assertTrue(pair.offers.size <= 2)
            if (pair.offers.isNotEmpty()) assertEquals(pair.offers.first().plan, pair.first)
        }
    }
}
