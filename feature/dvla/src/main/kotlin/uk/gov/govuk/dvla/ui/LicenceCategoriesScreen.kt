package uk.gov.govuk.dvla.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import uk.gov.govuk.design.ui.component.BodyBoldLabel
import uk.gov.govuk.design.ui.component.BodyRegularLabel
import uk.gov.govuk.design.ui.component.ExternalLinkListItem
import uk.gov.govuk.design.ui.component.ExtraLargeVerticalSpacer
import uk.gov.govuk.design.ui.component.FullScreenHeader
import uk.gov.govuk.design.ui.component.LargeTitleBoldLabel
import uk.gov.govuk.design.ui.component.LargeVerticalSpacer
import uk.gov.govuk.design.ui.component.RunOnceLaunchedEffect
import uk.gov.govuk.design.ui.component.SectionHeadingLabel
import uk.gov.govuk.design.ui.component.SmallVerticalSpacer
import uk.gov.govuk.design.ui.model.HeaderDismissStyle
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dvla.R
import uk.gov.govuk.dvla.domain.EntitlementType
import uk.gov.govuk.dvla.ui.component.CategoryListItem
import uk.gov.govuk.dvla.ui.model.LicenceCategoriesUiModel
import uk.gov.govuk.dvla.ui.model.LicenceCategoryGroupUiModel
import uk.gov.govuk.dvla.ui.model.LicenceCategoryLinkUiModel
import uk.gov.govuk.dvla.ui.model.LicenceCategoryUiModel

@Composable
internal fun LicenceCategoriesScreen(
    categories: LicenceCategoriesUiModel,
    onBack: () -> Unit,
    onPageView: (title: String) -> Unit,
    onCategoryInfoClick: (code: String, type: EntitlementType) -> Unit,
    onGuidanceLinkClick: (text: String, url: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val title = stringResource(R.string.licence_categories_title)

    RunOnceLaunchedEffect {
        onPageView(title)
    }

    Column(
        modifier = modifier
            .safeDrawingPadding()
            .fillMaxWidth()
    ) {
        FullScreenHeader(dismissStyle = HeaderDismissStyle.Back(onBack))

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = GovUkTheme.spacing.medium)
        ) {
            LargeTitleBoldLabel(
                text = title,
                modifier = Modifier
                    .semantics { heading() }
            )

            Spacer(Modifier.height(12.dp))

            BodyRegularLabel(text = stringResource(R.string.licence_categories_intro))

            ExtraLargeVerticalSpacer()

            CategorySection(
                title = stringResource(R.string.licence_categories_can_drive_header),
                groups = categories.canDrive,
                onInfoClick = onCategoryInfoClick
            )

            CategorySection(
                title = stringResource(R.string.licence_categories_provisionally_drive_header),
                groups = categories.provisionallyDrive,
                onInfoClick = onCategoryInfoClick
            )

            CategorySection(
                title = stringResource(R.string.licence_categories_expired_header),
                groups = categories.expired,
                onInfoClick = onCategoryInfoClick
            )

            Guidance(
                links = categories.guidanceLinks,
                onLinkClick = onGuidanceLinkClick
            )

            LargeVerticalSpacer()
        }
    }
}

@Composable
private fun CategorySection(
    title: String,
    groups: List<LicenceCategoryGroupUiModel>,
    onInfoClick: (code: String, type: EntitlementType) -> Unit
) {
    if (groups.isEmpty()) return

    SectionHeadingLabel(title3 = title)

    groups.forEachIndexed { index, group ->
        if (index > 0) Spacer(Modifier.height(36.dp))

        CategoryGroup(group = group, onInfoClick = onInfoClick)
    }

    Spacer(Modifier.height(48.dp))
}

@Composable
private fun CategoryGroup(
    group: LicenceCategoryGroupUiModel,
    onInfoClick: (code: String, type: EntitlementType) -> Unit
) {
    BodyBoldLabel(text = group.title, modifier = Modifier.semantics { heading() })

    SmallVerticalSpacer()

    group.categories.forEachIndexed { index, category ->
        CategoryListItem(
            category = category,
            onInfoClick = { category.type?.let { type -> onInfoClick(category.code, type) } },
            showDivider = index != group.categories.lastIndex
        )
    }
}

@Composable
private fun Guidance(
    links: List<LicenceCategoryLinkUiModel>,
    onLinkClick: (text: String, url: String) -> Unit
) {
    if (links.isEmpty()) return

    SectionHeadingLabel(title3 = stringResource(R.string.licence_categories_guidance_header))

    links.forEachIndexed { index, link ->
        ExternalLinkListItem(
            title = link.text,
            onClick = { onLinkClick(link.text, link.url) },
            background = GovUkTheme.colourScheme.surfaces.listAlt,
            isFirst = index == 0,
            isLast = index == links.lastIndex
        )
    }
}

@PreviewLightDark
@Composable
internal fun LicenceCategoriesScreenPreview() {
    GovUkTheme {
        Box(modifier = Modifier.background(GovUkTheme.colourScheme.surfaces.background)) {
            LicenceCategoriesScreen(
                categories = LicenceCategoriesUiModel(
                    canDrive = listOf(
                        LicenceCategoryGroupUiModel(
                            "Mopeds",
                            listOf(
                                LicenceCategoryUiModel("P", R.drawable.ic_licence_cat_p),
                                LicenceCategoryUiModel("AM", R.drawable.ic_licence_cat_am)
                            )
                        ),
                        LicenceCategoryGroupUiModel(
                            "Cars",
                            listOf(
                                LicenceCategoryUiModel("B", R.drawable.ic_licence_cat_b),
                                LicenceCategoryUiModel("BE", R.drawable.ic_licence_cat_be)
                            )
                        ),
                        LicenceCategoryGroupUiModel(
                            "Other vehicles",
                            listOf(LicenceCategoryUiModel("f"), LicenceCategoryUiModel("k"))
                        )
                    ),
                    provisionallyDrive = listOf(
                        LicenceCategoryGroupUiModel(
                            "Motorcycles",
                            listOf(LicenceCategoryUiModel("A", R.drawable.ic_licence_cat_a))
                        )
                    ),
                    expired = listOf(
                        LicenceCategoryGroupUiModel(
                            "Medium-sized vehicles",
                            listOf(
                                LicenceCategoryUiModel("C1", R.drawable.ic_licence_cat_c1),
                                LicenceCategoryUiModel("C1E", R.drawable.ic_licence_cat_c1e)
                            )
                        ),
                        LicenceCategoryGroupUiModel(
                            "Minibuses",
                            listOf(
                                LicenceCategoryUiModel("D1", R.drawable.ic_licence_cat_d1),
                                LicenceCategoryUiModel("D1E", R.drawable.ic_licence_cat_d1e)
                            )
                        )
                    ),
                    guidanceLinks = listOf(
                        LicenceCategoryLinkUiModel("Adding categories to your licence", "https://www.gov.uk"),
                        LicenceCategoryLinkUiModel("Vehicle weights explained", "https://www.gov.uk"),
                        LicenceCategoryLinkUiModel("Compare old and new categories", "https://www.gov.uk")
                    )
                ),
                onBack = {},
                onPageView = {},
                onCategoryInfoClick = { _, _ -> },
                onGuidanceLinkClick = { _, _ -> }
            )
        }
    }
}
