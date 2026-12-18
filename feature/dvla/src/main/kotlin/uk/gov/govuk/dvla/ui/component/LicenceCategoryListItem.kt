package uk.gov.govuk.dvla.ui.component

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import uk.gov.govuk.design.ui.component.LargeTitleBoldLabel
import uk.gov.govuk.design.ui.component.ListDivider
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dvla.R
import uk.gov.govuk.dvla.ui.model.CategoryListItemColours
import uk.gov.govuk.dvla.ui.model.LicenceCategoryUiModel
import uk.gov.govuk.dvla.util.toSpacedString

@Composable
internal fun CategoryListItem(
    category: LicenceCategoryUiModel,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true
) {
    val categoryAltText = stringResource(R.string.licence_category_alt_text, category.code.toSpacedString())
    val altText = category.status?.let { "$categoryAltText, $it" } ?: categoryAltText

    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val colours = resolveCategoryListItemColours(isFocused = isFocused)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colours.background)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onInfoClick
            )
            .clearAndSetSemantics {
                contentDescription = altText
                onClick {
                    onInfoClick()
                    true
                }
            }
            .padding(horizontal = GovUkTheme.spacing.medium)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LargeTitleBoldLabel(
                    text = category.code,
                    color = colours.content,
                    modifier = Modifier.weight(1f)
                )

                category.icon?.let { icon ->
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = null,
                        tint = colours.content
                    )
                    Spacer(Modifier.width(12.dp))
                }

                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = colours.infoIcon
                    )
                }
            }

            // expired indicator
            category.status?.let {
                Spacer(Modifier.height(12.dp))
                LicenceCategoryExpiredIndicator(
                    text = it,
                    style = ExpiredIndicatorStyle.CATEGORIES_LIST,
                    contentColour = colours.content,
                    dotColour = colours.statusIndicator
                )
            }
        }

        if (showDivider) {
            ListDivider(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun resolveCategoryListItemColours(
    isFocused: Boolean
): CategoryListItemColours = if (isFocused) {
    val focusedContent = GovUkTheme.colourScheme.textAndIcons.focused
    CategoryListItemColours(
        background = GovUkTheme.colourScheme.surfaces.focused,
        content = focusedContent,
        infoIcon = focusedContent,
        statusIndicator = focusedContent
    )
} else {
    CategoryListItemColours(
        background = Color.Transparent,
        content = GovUkTheme.colourScheme.textAndIcons.primary,
        infoIcon = GovUkTheme.colourScheme.textAndIcons.link,
        statusIndicator = GovUkTheme.colourScheme.surfaces.statusIndicatorExpired
    )
}

@PreviewLightDark
@Composable
private fun CategoryListItemPreview() {
    GovUkTheme {
        Column(modifier = Modifier.background(GovUkTheme.colourScheme.surfaces.background)) {
            CategoryListItem(
                category = LicenceCategoryUiModel("P", R.drawable.ic_licence_cat_p),
                onInfoClick = {}
            )
            CategoryListItem(
                category = LicenceCategoryUiModel("C1", R.drawable.ic_licence_cat_c1, status = "Expired"),
                onInfoClick = {}
            )
            CategoryListItem(
                category = LicenceCategoryUiModel("BE", R.drawable.ic_licence_cat_be),
                onInfoClick = {}
            )
            CategoryListItem(
                category = LicenceCategoryUiModel("f", status = "Expired"),
                onInfoClick = {},
                showDivider = false
            )
        }
    }
}
