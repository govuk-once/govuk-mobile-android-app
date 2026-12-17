package uk.gov.govuk.dwp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uk.gov.govuk.dwp.data.BenefitsRepo
import uk.gov.govuk.dwp.data.remote.BenefitsResult
import uk.gov.govuk.dwp.domain.plus
import uk.gov.govuk.dwp.domain.toDomainModel
import uk.gov.govuk.dwp.mapper.PersonalDetailsMapper
import uk.gov.govuk.dwp.ui.model.PersonalDetailsUiModel

internal sealed interface PersonalDetailsUiState {
    data object Loading : PersonalDetailsUiState
    data class Success(
        val details: PersonalDetailsUiModel
    ) : PersonalDetailsUiState
    data object Error : PersonalDetailsUiState
}

@HiltViewModel
internal class PersonalDetailsViewModel @Inject constructor(
    private val benefitsRepo: BenefitsRepo,
    private val mapper: PersonalDetailsMapper
) : ViewModel() {
    private val _uiState = MutableStateFlow<PersonalDetailsUiState>(PersonalDetailsUiState.Loading)
    val uiState = _uiState.asStateFlow()

    init {
        fetchPersonalDetails()
    }

    private fun fetchPersonalDetails() {
        viewModelScope.launch {
            val bioDetails = when (val bio = benefitsRepo.getCoreBio()) {
                is BenefitsResult.Success -> bio.value.toDomainModel()
                is BenefitsResult.NotFound, is BenefitsResult.DeviceOffline, is BenefitsResult.Error -> null
            }
            val contactDetails = when (val preferences = benefitsRepo.getCitizenPreference()) {
                is BenefitsResult.Success -> preferences.value.toDomainModel()
                is BenefitsResult.NotFound, is BenefitsResult.DeviceOffline, is BenefitsResult.Error -> null
            }
            val ninoDetails = when (val nino = benefitsRepo.getNino()) {
                is BenefitsResult.Success -> nino.value.toDomainModel()
                is BenefitsResult.NotFound, is BenefitsResult.DeviceOffline, is BenefitsResult.Error -> null
            }

            val details = listOfNotNull(bioDetails, contactDetails, ninoDetails)
                .reduceOrNull { combined, next -> combined + next }
            _uiState.value = if (details == null) {
                PersonalDetailsUiState.Error
            } else {
                PersonalDetailsUiState.Success(mapper.toUiModel(details))
            }
        }
    }
}
