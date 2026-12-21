package uk.gov.govuk.dwp.util

import uk.gov.govuk.dwp.data.remote.model.PaymentData
import uk.gov.govuk.dwp.data.remote.model.PaymentsQueryResponse

private const val PAGE_SIZE = 6

internal fun paginatePaymentHistory(
    benefitCode: String,
    paymentHistory: List<PaymentsQueryResponse>
): List<List<PaymentsQueryResponse>> = paymentHistory
    .filter { it.benefitShortName == benefitCode }
    .sortedByDescending { it.dueDate }
    .chunked(PAGE_SIZE)

internal fun resolveBenefitName(
    benefitCode: String,
    upcomingPayments: List<PaymentData>,
    paymentHistory: List<PaymentsQueryResponse>
): String {
    // Prefer the name shown on the upcoming payment card, even before any payments have been made.
    val upcomingBenefit = upcomingPayments.asSequence()
        .flatMap { it.amountsPerBenefitCode }
        .firstOrNull { it.benefitShortName == benefitCode }
    return upcomingBenefit?.benefitName
        ?: paymentHistory.firstOrNull { it.benefitShortName == benefitCode }?.benefitName.orEmpty()
}
