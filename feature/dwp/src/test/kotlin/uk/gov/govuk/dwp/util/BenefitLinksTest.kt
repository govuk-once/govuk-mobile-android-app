package uk.gov.govuk.dwp.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BenefitLinksTest {
    @Test
    fun returnsSignInUrlForUniversalCredit() {
        assertEquals("https://www.gov.uk/sign-in-universal-credit", getBenefitLink("UC"))
    }

    @Test
    fun returnsGuidanceUrlForDisabilityLivingAllowance() {
        assertEquals("https://www.gov.uk/dla-disability-living-allowance-benefit", getBenefitLink("DLA"))
    }

    @Test
    fun returnsNullForBenefitWithoutALink() {
        assertNull(getBenefitLink("BL"))
    }
}
