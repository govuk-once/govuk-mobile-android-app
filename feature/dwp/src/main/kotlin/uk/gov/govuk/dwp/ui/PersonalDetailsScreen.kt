package uk.gov.govuk.dwp.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uk.gov.govuk.design.ui.component.BodyBoldLabel
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.component.FullScreenHeader
import uk.gov.govuk.design.ui.component.ListDivider
import uk.gov.govuk.design.ui.model.HeaderDismissStyle
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.PersonalDetailsUiState
import uk.gov.govuk.dwp.PersonalDetailsViewModel
import uk.gov.govuk.dwp.R
import uk.gov.govuk.dwp.ui.model.PersonalDetailsUiModel

@Composable
internal fun PersonalDetailsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: PersonalDetailsViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // TODO: Loading and Error states both fall back to an empty model and user would see a blank screen, we need loading/error screen.
    val details = (state as? PersonalDetailsUiState.Success)?.details ?: PersonalDetailsUiModel()
    PersonalDetailsScreen(details = details, onBack = onBack, modifier = modifier)
}

@Composable
internal fun PersonalDetailsScreen(
    details: PersonalDetailsUiModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = listOfNotNull(
        details.name?.let { stringResource(R.string.dwp_full_name) to it },
        details.dateOfBirth?.let { stringResource(R.string.dwp_date_of_birth) to it },
        details.nationalInsuranceNumber?.let { stringResource(R.string.dwp_nino) to it },
        details.address
            .flatMap { it.split(',') }
            .map(String::trim)
            .filter(String::isNotEmpty)
            .takeIf { it.isNotEmpty() }
            ?.let { stringResource(R.string.dwp_home_address) to it.joinToString("\n") },
        details.mobilePhone?.let { stringResource(R.string.dwp_mobile_phone) to it },
        details.email?.let { stringResource(R.string.dwp_email_address) to it }
    )
    Column(
        modifier.fillMaxSize()
    ) {
        FullScreenHeader(
            text = stringResource(R.string.dwp_personal_details),
            dismissStyle = HeaderDismissStyle.Back(onBack)
        )
        LazyColumn(
            Modifier.fillMaxWidth().padding(horizontal = GovUkTheme.spacing.medium)
        ) {
            itemsIndexed(rows) { index, (label, value) ->
                Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                    BodyBoldLabel(text = label)
                    Spacer(Modifier.height(4.dp))
                    BodyRegularLabel(
                        text = value,
                        modifier = Modifier.semantics {
                            text = AnnotatedString(value.replace('\n', ' '))
                        }
                    )
                }
                if (index < rows.lastIndex) {
                    ListDivider()
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
internal fun PersonalDetailsScreenPreview() {
    GovUkTheme {
        PersonalDetailsScreen(
            details = PersonalDetailsUiModel(
                name = "Jane Doe",
                dateOfBirth = "5 January 1978",
                nationalInsuranceNumber = "AB 12 34 56 C",
                address = listOf("101 Street", "London", "SE23 3AB"),
                mobilePhone = "0770000000",
                email = "jane.doe@example.com"
            ),
            onBack = {}
        )
    }
}
