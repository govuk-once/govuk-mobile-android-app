package uk.gov.govuk.dwp.util

private val benefitLinks = mapOf(
    "AA" to "https://www.gov.uk/attendance-allowance",
    "CA" to "https://www.gov.uk/carers-allowance",
    "DLA" to "https://www.gov.uk/dla-disability-living-allowance-benefit",
    "ESA" to "https://www.gov.uk/employment-support-allowance",
    "IS" to "https://www.gov.uk/income-support",
    "JSA" to "https://www.gov.uk/jobseekers-allowance",
    "PC" to "https://www.gov.uk/pension-credit",
    "PIP" to "https://www.gov.uk/pip",
    "SP" to "https://www.gov.uk/new-state-pension",
    "UC" to "https://www.gov.uk/sign-in-universal-credit"
)

internal fun getBenefitLink(
    benefitCode: String
): String? = benefitLinks[benefitCode]
