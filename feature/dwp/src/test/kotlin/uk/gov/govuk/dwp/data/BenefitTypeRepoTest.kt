package uk.gov.govuk.dwp.data

import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import uk.gov.govuk.data.auth.AuthRepo
import uk.gov.govuk.dwp.data.remote.BenefitTypeApi

class BenefitTypeRepoTest {
    private val benefitTypeApi = mockk<BenefitTypeApi>(relaxed = true)
    private val authRepo = mockk<AuthRepo>(relaxed = true)
    private lateinit var benefitTypeRepo: BenefitTypeRepo

    @Before
    fun setup() {
        benefitTypeRepo = BenefitTypeRepo(benefitTypeApi, authRepo)
    }

    @Test
    fun `Get benefit types performs API call`() = runTest {
        benefitTypeRepo.getBenefitTypes()

        coVerify(exactly = 1) {
            benefitTypeApi.getBenefitTypes()
        }
    }

    @Test
    fun `Get benefit type performs API call`() = runTest {
        benefitTypeRepo.getBenefitType("dla")

        coVerify(exactly = 1) {
            benefitTypeApi.getBenefitType("dla")
        }
    }
}
