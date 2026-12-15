package uk.gov.govuk.dvla.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import uk.gov.govuk.design.ui.component.NonTappableCard
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dvla.R

@Composable
internal fun NoDrivingCategoriesCard(
    modifier: Modifier = Modifier
) {
    NonTappableCard(
        body = stringResource(R.string.licence_categories_cannot_drive_empty_state),
        modifier = modifier
    )
}

@PreviewLightDark
@Composable
internal fun NoDrivingCategoriesCardPreview() {
    GovUkTheme {
        NoDrivingCategoriesCard()
    }
}
