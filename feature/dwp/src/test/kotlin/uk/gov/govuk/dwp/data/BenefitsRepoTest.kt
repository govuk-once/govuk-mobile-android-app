package uk.gov.govuk.dwp.data

import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import uk.gov.govuk.data.auth.AuthRepo
import uk.gov.govuk.dwp.data.remote.PaymentsApi
import uk.gov.govuk.dwp.data.remote.PersonalApi

class BenefitsRepoTest {
    private val paymentsApi = mockk<PaymentsApi>(relaxed = true)
    private val personalApi = mockk<PersonalApi>(relaxed = true)
    private val authRepo = mockk<AuthRepo>(relaxed = true)
    private lateinit var benefitsRepo: BenefitsRepo

    @Before
    fun setup() {
        benefitsRepo = BenefitsRepo(paymentsApi, personalApi, authRepo)
    }

    @Test
    fun `Get bio performs API call`() = runTest {
        benefitsRepo.getCoreBio()

        coVerify(exactly = 1) {
            personalApi.getCoreBio()
        }
    }

    @Test
    fun `Get award details performs API call`() = runTest {
        benefitsRepo.getAwardDetails()

        coVerify(exactly = 1) {
            paymentsApi.getAwardDetails()
        }
    }

    @Test
    fun `Get payments query performs API call`() = runTest {
        benefitsRepo.getPaymentsQuery()

        coVerify(exactly = 1) {
            paymentsApi.getPaymentsQuery()
        }
    }

    @Test
    fun `Get award aggregator performs API call`() = runTest {
        benefitsRepo.getAwardAggregator()

        coVerify(exactly = 1) { paymentsApi.getAwardAggregator() }
    }

    @Test
    fun `Get capi claims performs API call`() = runTest {
        benefitsRepo.getCapiClaims()

        coVerify(exactly = 1) { paymentsApi.getCapiClaims() }
    }

    @Test
    fun `Bank validation performs API call with supplied headers`() = runTest {
        benefitsRepo.bankValidation("correlation-id", "system")

        coVerify(exactly = 1) {
            paymentsApi.bankValidation("correlation-id", "system", any())
        }
    }

    @Test
    fun `Get citizen preference performs API call`() = runTest {
        benefitsRepo.getCitizenPreference()

        coVerify(exactly = 1) { personalApi.getCitizenPreference() }
    }

    @Test
    fun `Get relationship performs API call`() = runTest {
        benefitsRepo.getRelationship()

        coVerify(exactly = 1) { personalApi.getRelationship() }
    }

    @Test
    fun `Get nationality performs API call`() = runTest {
        benefitsRepo.getNationality()

        coVerify(exactly = 1) { personalApi.getNationality() }
    }

    @Test
    fun `Get jsaps notes performs API call`() = runTest {
        benefitsRepo.getJsapsNotes()

        coVerify(exactly = 1) { personalApi.getJsapsNotes() }
    }

    @Test
    fun `Get nino performs API call`() = runTest {
        benefitsRepo.getNino()

        coVerify(exactly = 1) { personalApi.getNino() }
    }

    @Test
    fun `Get residency performs API call`() = runTest {
        benefitsRepo.getResidency()

        coVerify(exactly = 1) { personalApi.getResidency() }
    }

    @Test
    fun `Get guid performs API call`() = runTest {
        benefitsRepo.getGuid()

        coVerify(exactly = 1) { personalApi.getGuid() }
    }
}
