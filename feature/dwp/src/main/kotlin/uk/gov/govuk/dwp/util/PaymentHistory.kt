package uk.gov.govuk.dwp.util

import uk.gov.govuk.dwp.data.remote.model.PaymentsQueryData

private const val PAGE_SIZE = 6

internal fun paginatePaymentHistory(
    benefitCode: String,
    paymentHistory: List<PaymentsQueryData>
): List<List<PaymentsQueryData>> = paymentHistory
    .filter { it.benefitShortName == benefitCode }
    .sortedByDescending { it.dueDate }
    .chunked(PAGE_SIZE)
