package uk.gov.govuk.dwp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uk.gov.govuk.dwp.data.BenefitTypeRepo
import uk.gov.govuk.dwp.data.BenefitsRepo
import uk.gov.govuk.dwp.data.remote.BenefitsResult
import uk.gov.govuk.dwp.data.remote.model.AwardDetailsResponse
import uk.gov.govuk.dwp.data.remote.model.BenefitTypeResponse
import uk.gov.govuk.dwp.data.remote.model.PaymentsQueryResponse

internal sealed interface BenefitTypesUiState {
    data object Loading : BenefitTypesUiState
    data class Loaded(
        val benefitTypes: List<BenefitTypeResponse>
    ) : BenefitTypesUiState
    data object Error : BenefitTypesUiState
}

internal sealed interface AwardDetailsUiState {
    data object Loading : AwardDetailsUiState
    data class Loaded(
        val awardDetails: AwardDetailsResponse
    ) : AwardDetailsUiState
    data object Error : AwardDetailsUiState
}

internal sealed interface PaymentsQueryUiState {
    data object Loading : PaymentsQueryUiState
    data class Loaded(
        val paymentsQuery: PaymentsQueryResponse
    ) : PaymentsQueryUiState
    data object Error : PaymentsQueryUiState
}

@HiltViewModel
internal class BenefitsViewModel
@Inject
constructor(
    private val benefitsRepo: BenefitsRepo,
    private val benefitTypeRepo: BenefitTypeRepo
) : ViewModel() {

    private val _benefitTypesState: MutableStateFlow<BenefitTypesUiState> =
        MutableStateFlow(BenefitTypesUiState.Loading)
    val benefitTypesState = _benefitTypesState.asStateFlow()

    private val _awardDetailsState: MutableStateFlow<AwardDetailsUiState> =
        MutableStateFlow(AwardDetailsUiState.Loading)
    val awardDetailsState = _awardDetailsState.asStateFlow()

    private val _paymentsQueryState: MutableStateFlow<PaymentsQueryUiState> =
        MutableStateFlow(PaymentsQueryUiState.Loading)
    val paymentsQueryState = _paymentsQueryState.asStateFlow()

    init {
        viewModelScope.launch {
            val benefitTypeResult = benefitTypeRepo.getBenefitTypes()
            _benefitTypesState.value = when (benefitTypeResult) {
                is BenefitsResult.Success -> BenefitTypesUiState.Loaded(benefitTypeResult.value)
                else -> BenefitTypesUiState.Error
            }

            val awardDetailsResult = benefitsRepo.getAwardDetails()
            _awardDetailsState.value = when (awardDetailsResult) {
                is BenefitsResult.Success -> AwardDetailsUiState.Loaded(awardDetailsResult.value)
                else -> AwardDetailsUiState.Error
            }

            val paymentsQueryResult = benefitsRepo.getPaymentsQuery()
            _paymentsQueryState.value = when (paymentsQueryResult) {
                is BenefitsResult.Success -> PaymentsQueryUiState.Loaded(paymentsQueryResult.value)
                else -> PaymentsQueryUiState.Error
            }

//            benefitsRepo.getAwardDetails()
//            benefitsRepo.getPaymentsQuery()
//            benefitsRepo.getAwardAggregator()
//            benefitsRepo.getCapiClaims()
//            benefitsRepo.bankValidation("", "")
//
//            benefitsRepo.getCoreBio()
//            benefitsRepo.getCitizenPreference()
//            benefitsRepo.getRelationship()
//            benefitsRepo.getNationality()
//            benefitsRepo.getJsapsNotes()
//            benefitsRepo.getNino()
//            benefitsRepo.getResidency()
//            benefitsRepo.getGuid()
//
//            benefitTypeRepo.getBenefitTypes()
//            benefitTypeRepo.getBenefitType(code = "dla")
        }
    }
}
