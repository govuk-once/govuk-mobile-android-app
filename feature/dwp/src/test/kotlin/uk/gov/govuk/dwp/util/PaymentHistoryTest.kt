package uk.gov.govuk.dwp.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import uk.gov.govuk.dwp.data.remote.model.PaymentsQueryData

class PaymentHistoryTest {
    @Test
    fun filtersByBenefitAndPaginatesNewestPaymentsFirst() {
        val payments = (1..7).map { day ->
            val date = "2026-10-${day.toString().padStart(2, '0')}"
            payment(benefitCode = "DLA", dueDate = date)
        }
        val otherBenefit = payment(benefitCode = "SP", dueDate = "2026-11-01")
        val history = payments.take(3) + otherBenefit + payments.drop(3)

        assertEquals(
            listOf(payments.drop(1).reversed(), listOf(payments.first())),
            paginatePaymentHistory("DLA", history)
        )
    }

    @Test
    fun returnsNoPagesWhenBenefitHasNoPayments() {
        val history = listOf(payment(benefitCode = "SP", dueDate = "2026-11-01"))

        assertTrue(paginatePaymentHistory("DLA", history).isEmpty())
    }

    @Test
    fun prefersBenefitNameFromUpcomingPayments() {
        val history = listOf(payment("DLA", "2026-10-01").copy(benefitName = "Previous name"))

        assertEquals(
            "Disability Living Allowance",
            resolveBenefitName("DLA", latestUpcomingPayments().data.upcoming.data, history)
        )
    }

    @Test
    fun fallsBackToBenefitNameFromPaymentHistory() {
        val history = listOf(payment("IB", "2026-10-01").copy(benefitName = "Incapacity Benefit"))

        assertEquals("Incapacity Benefit", resolveBenefitName("IB", emptyList(), history))
    }

    @Test
    fun returnsEmptyNameWhenBenefitIsMissing() {
        val history = listOf(payment("DLA", "2026-10-01"))

        assertEquals("", resolveBenefitName("IB", emptyList(), history))
    }

    private fun payment(
        benefitCode: String,
        dueDate: String
    ) = PaymentsQueryData(
        deductionAmount = "0",
        awardAmount = "500",
        benefitName = "",
        benefitShortName = benefitCode,
        amount = "500",
        status = "Issued",
        dueDate = dueDate,
        translatedDueDate = ""
    )
}
