package uk.gov.govuk.dwp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch
import uk.gov.govuk.dwp.data.BenefitsRepo

@HiltViewModel
internal class BenefitsViewModel
@Inject
constructor(
    private val benefitsRepo: BenefitsRepo
) : ViewModel() {
    //    TODO: Analytics

    init {
        viewModelScope.launch {
            benefitsRepo.getAwardDetails()
            benefitsRepo.getPaymentsQuery()
            benefitsRepo.getAwardAggregator()
            benefitsRepo.getCapiClaims()
            benefitsRepo.bankValidation("", "")

            benefitsRepo.getCoreBio()
            benefitsRepo.getCitizenPreference()
            benefitsRepo.getRelationship()
            benefitsRepo.getNationality()
            benefitsRepo.getJsapsNotes()
            benefitsRepo.getNino()
            benefitsRepo.getResidency()
            benefitsRepo.getGuid()
        }
    }
}
