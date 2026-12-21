package uk.gov.govuk.dwp.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.component.ListDivider
import uk.gov.govuk.design.ui.component.Title3BoldLabel
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.R

@Composable
internal fun PersonalDetailsCard(
    name: String?,
    onClick: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Title3BoldLabel(text = stringResource(R.string.dwp_personal_details))
        Spacer(Modifier.height(12.dp))
        Card(
            modifier = Modifier.fillMaxWidth()
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = GovUkTheme.colourScheme.surfaces.cardDefault)
        ) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                BodyRegularLabel(text = name.orEmpty(), modifier = Modifier.padding(vertical = 16.dp))
                ListDivider()
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BodyRegularLabel(
                        text = stringResource(R.string.dwp_view_personal_details),
                        modifier = Modifier.weight(1f),
                        color = GovUkTheme.colourScheme.textAndIcons.link
                    )
                    Icon(
                        painter = painterResource(R.drawable.outline_keyboard_arrow_right_24),
                        contentDescription = null,
                        tint = GovUkTheme.colourScheme.textAndIcons.link
                    )
                }
            }
        }
    }
}

@PreviewLightDark
@Composable
internal fun PersonalDetailsCardPreview() {
    GovUkTheme {
        PersonalDetailsCard(name = "Jane Doe", onClick = {})
    }
}
