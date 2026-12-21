package uk.gov.govuk.dwp

import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import uk.gov.govuk.dwp.data.BenefitsRepo
import uk.gov.govuk.dwp.data.remote.BenefitsResult
import uk.gov.govuk.dwp.data.remote.model.BioData
import uk.gov.govuk.dwp.data.remote.model.CitizenIdentifier
import uk.gov.govuk.dwp.data.remote.model.CitizenPreferenceData
import uk.gov.govuk.dwp.data.remote.model.CitizenPreferenceResponse
import uk.gov.govuk.dwp.data.remote.model.CoreBioResponse
import uk.gov.govuk.dwp.data.remote.model.NinoResponse
import uk.gov.govuk.dwp.mapper.PersonalDetailsMapper
import uk.gov.govuk.dwp.ui.model.PersonalDetailsUiModel

@OptIn(ExperimentalCoroutinesApi::class)
class PersonalDetailsViewModelTest {
    private val repo = mockk<BenefitsRepo>(relaxed = true)
    private val mapper = PersonalDetailsMapper()
    private val dispatcher = StandardTestDispatcher()

    @Before fun setup() {
        Dispatchers.setMain(dispatcher)
    }

    @After fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loads and maps successful personal data`() = runTest(dispatcher) {
        coEvery { repo.getCoreBio() } returns BenefitsResult.Success(
            CoreBioResponse(data = BioData("1978-01-05", "Jane", "Doe"))
        )
        coEvery { repo.getCitizenPreference() } returns BenefitsResult.Success(
            CitizenPreferenceResponse(
                CitizenPreferenceData(
                    mobileNumbers = listOf("07700900457"),
                    landlineNumbers = emptyList(),
                    emailAddresses = listOf("jane@example.com"),
                    correspondenceIsResidential = true,
                    correspondenceAddresses = listOf("101 Street", "London", "SE23 6FH"),
                    reasonableAdjustments = emptyList()
                )
            )
        )
        coEvery { repo.getNino() } returns BenefitsResult.Success(NinoResponse(CitizenIdentifier("NINO", "AB 12 34 56 C")))

        val viewModel = PersonalDetailsViewModel(repo, mapper)
        assertEquals(PersonalDetailsUiState.Loading, viewModel.uiState.value)
        advanceUntilIdle()

        assertEquals(
            PersonalDetailsUiState.Success(
                PersonalDetailsUiModel(
                    name = "Jane Doe",
                    dateOfBirth = "5 January 1978",
                    nationalInsuranceNumber = "AB 12 34 56 C",
                    address = listOf("101 Street", "London", "SE23 6FH"),
                    mobilePhone = "07700900457",
                    email = "jane@example.com"
                )
            ),
            viewModel.uiState.value
        )
    }

    @Test
    fun `reports error when every personal data request fails`() = runTest(dispatcher) {
        coEvery { repo.getCoreBio() } returns BenefitsResult.Error()
        coEvery { repo.getCitizenPreference() } returns BenefitsResult.Error()
        coEvery { repo.getNino() } returns BenefitsResult.Error()

        val viewModel = PersonalDetailsViewModel(repo, mapper)
        advanceUntilIdle()

        assertEquals(PersonalDetailsUiState.Error, viewModel.uiState.value)
    }

    @Test
    fun `keeps successful fields when other personal data requests fail`() = runTest(dispatcher) {
        coEvery { repo.getCoreBio() } returns BenefitsResult.Success(
            CoreBioResponse(data = BioData("1978-01-05", "Jane", "Doe"))
        )
        coEvery { repo.getCitizenPreference() } returns BenefitsResult.Error()
        coEvery { repo.getNino() } returns BenefitsResult.DeviceOffline()

        val viewModel = PersonalDetailsViewModel(repo, mapper)
        advanceUntilIdle()

        assertEquals(
            PersonalDetailsUiState.Success(
                PersonalDetailsUiModel(name = "Jane Doe", dateOfBirth = "5 January 1978")
            ),
            viewModel.uiState.value
        )
    }
}
