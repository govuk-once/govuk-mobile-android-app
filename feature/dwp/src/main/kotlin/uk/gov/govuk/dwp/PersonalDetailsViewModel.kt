package uk.gov.govuk.dwp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import uk.gov.govuk.dwp.data.BenefitsRepo
import uk.gov.govuk.dwp.data.remote.BenefitsResult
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
            val bioRequest = async { benefitsRepo.getCoreBio() }
            val preferencesRequest = async { benefitsRepo.getCitizenPreference() }
            val ninoRequest = async { benefitsRepo.getNino() }

            val bio = when (val result = bioRequest.await()) {
                is BenefitsResult.Success -> result.value
                is BenefitsResult.NotFound, is BenefitsResult.DeviceOffline, is BenefitsResult.Error -> null
            }
            val preferences = when (val result = preferencesRequest.await()) {
                is BenefitsResult.Success -> result.value
                is BenefitsResult.NotFound, is BenefitsResult.DeviceOffline, is BenefitsResult.Error -> null
            }
            val nino = when (val result = ninoRequest.await()) {
                is BenefitsResult.Success -> result.value
                is BenefitsResult.NotFound, is BenefitsResult.DeviceOffline, is BenefitsResult.Error -> null
            }

            _uiState.value = if (bio == null && preferences == null && nino == null) {
                PersonalDetailsUiState.Error
            } else {
                PersonalDetailsUiState.Success(mapper.toUiModel(toDomainModel(bio, preferences, nino)))
            }
        }
    }
}
