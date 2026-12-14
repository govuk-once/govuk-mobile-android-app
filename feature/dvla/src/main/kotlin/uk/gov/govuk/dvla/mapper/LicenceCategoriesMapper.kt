package uk.gov.govuk.dvla.mapper

import java.time.LocalDate
import javax.inject.Inject
import uk.gov.govuk.config.data.remote.model.DvlaUrls
import uk.gov.govuk.dvla.R
import uk.gov.govuk.dvla.domain.Entitlement
import uk.gov.govuk.dvla.domain.EntitlementStatus
import uk.gov.govuk.dvla.domain.EntitlementType
import uk.gov.govuk.dvla.ui.model.LicenceCategoriesUiModel
import uk.gov.govuk.dvla.ui.model.LicenceCategoryDetailUiModel
import uk.gov.govuk.dvla.ui.model.LicenceCategoryGroupUiModel
import uk.gov.govuk.dvla.ui.model.LicenceCategoryLinkUiModel
import uk.gov.govuk.dvla.ui.model.LicenceCategoryRestrictionUiModel
import uk.gov.govuk.dvla.ui.model.LicenceCategoryUiModel
import uk.gov.govuk.dvla.util.StringProvider
import uk.gov.govuk.dvla.util.isDateWithinDayRange
import uk.gov.govuk.dvla.util.isInThePast
import uk.gov.govuk.dvla.util.resolveDaysUntil
import uk.gov.govuk.dvla.util.toSummaryDisplayFormat

internal class LicenceCategoriesMapper @Inject constructor(
    private val stringProvider: StringProvider
) {

    private companion object {
        const val EXPIRY_INDICATOR_DAYS = 60
    }

    fun toUiModel(
        entitlements: List<Entitlement>,
        dvlaUrls: DvlaUrls?
    ) = LicenceCategoriesUiModel(
        canDrive = entitlements.withStatusAndType(EntitlementStatus.VALID, EntitlementType.FULL).toCategoryGroups(),
        provisionallyDrive = entitlements.withStatusAndType(EntitlementStatus.VALID, EntitlementType.PROVISIONAL).toCategoryGroups(),
        expired = entitlements
            .withStatusAndType(EntitlementStatus.EXPIRED, EntitlementType.FULL, EntitlementType.PROVISIONAL)
            .toCategoryGroups(),
        guidanceLinks = dvlaUrls?.toGuidanceLinks().orEmpty()
    )

    @Suppress("ReturnCount")
    fun toDetailUiModel(
        entitlement: Entitlement
    ): LicenceCategoryDetailUiModel? {
        val isExpired = entitlement.categoryStatus == EntitlementStatus.EXPIRED

        // api returns uppercase codes but we display some lowercase
        val matchesCode: (LicenceCategoryUiModel) -> Boolean = {
            it.code.equals(entitlement.categoryCode, ignoreCase = true)
        }

        // code comes from allCategoryGroups catalogue, this would only fail if the nav args are wrong
        val group = allCategoryGroups.firstOrNull { it.categories.any(matchesCode) } ?: return null

        val headingStringRes = if (isExpired) {
            R.string.licence_category_detail_expired_header
        } else {
            when (entitlement.categoryType) {
                EntitlementType.FULL -> R.string.licence_category_detail_can_drive_header
                EntitlementType.PROVISIONAL -> R.string.licence_category_detail_provisionally_drive_header
                // not reachable from the UI (only FULL and PROVISIONAL are passed), needed for an exhaustive when
                EntitlementType.UNKNOWN -> return null
            }
        }

        return LicenceCategoryDetailUiModel(
            title = group.title,
            category = group.categories.first(matchesCode),
            expiryIndicator = entitlement.expiryDate?.toExpiryIndicator(),
            validFrom = entitlement.fromDate?.toSummaryDisplayFormat(),
            validTo = entitlement.expiryDate?.toSummaryDisplayFormat(),
            restrictions = entitlement.restrictions.map {
                LicenceCategoryRestrictionUiModel(
                    code = it.restrictionCode,
                    description = it.restrictionLiteral
                )
            },
            entitlementHeading = stringProvider.getString(headingStringRes),
            entitlementDescription = entitlement.categoryLegalLiteral.takeIf { it.isNotBlank() },
            status = if (isExpired) {
                stringProvider.getString(R.string.licence_category_detail_expired_status)
            } else {
                null
            }
        )
    }

    private fun LocalDate.toExpiryIndicator(): String? {
        if (isInThePast() || !isDateWithinDayRange(EXPIRY_INDICATOR_DAYS)) return null

        return stringProvider.resolveDaysUntil(
            this,
            R.string.licence_category_detail_expires_today,
            R.plurals.licence_category_detail_expires_in_days
        )
    }

    // entitlements a section (full, provisional, expired) shows
    private fun List<Entitlement>.withStatusAndType(
        status: EntitlementStatus,
        vararg types: EntitlementType
    ) = filter { it.categoryStatus == status && it.categoryType in types }

    // place categories under the group headings
    private fun List<Entitlement>.toCategoryGroups(): List<LicenceCategoryGroupUiModel> = allCategoryGroups
        .map { group -> group.copy(categories = this.categoriesHeldInGroup(group)) }
        .filter { it.categories.isNotEmpty() } // drop groups the customer holds nothing in

    // categories in the group that the customer holds
    // a category held under two types (e.g. B as FULL and PROVISIONAL) appears twice (once per type)
    private fun List<Entitlement>.categoriesHeldInGroup(
        group: LicenceCategoryGroupUiModel
    ): List<LicenceCategoryUiModel> = group.categories.flatMap { category ->
        // codes are returned as uppercase but we display some lowercase
        filter { it.categoryCode.equals(category.code, ignoreCase = true) }
            .map { category.copy(type = it.categoryType) }
    }

    // catalog of every category we display - order is the order on screen as per GOVUKAPP-4152
    private val allCategoryGroups: List<LicenceCategoryGroupUiModel> by lazy {
        listOf(
            // mopeds
            LicenceCategoryGroupUiModel(
                stringProvider.getString(R.string.categories_group_mopeds),
                listOf(
                    LicenceCategoryUiModel("P", R.drawable.ic_licence_cat_p),
                    LicenceCategoryUiModel("AM", R.drawable.ic_licence_cat_am),
                    LicenceCategoryUiModel("Q", R.drawable.ic_licence_cat_q)
                )
            ),
            // motorcycles
            LicenceCategoryGroupUiModel(
                stringProvider.getString(R.string.categories_group_motorcycles),
                listOf(
                    LicenceCategoryUiModel("A", R.drawable.ic_licence_cat_a),
                    LicenceCategoryUiModel("A1", R.drawable.ic_licence_cat_a1),
                    LicenceCategoryUiModel("A2", R.drawable.ic_licence_cat_a2)
                )
            ),
            // light vehicles
            LicenceCategoryGroupUiModel(
                stringProvider.getString(R.string.categories_group_light_vehicles),
                listOf(LicenceCategoryUiModel("B1", R.drawable.ic_licence_cat_b1))
            ),
            // cars
            LicenceCategoryGroupUiModel(
                stringProvider.getString(R.string.categories_group_cars),
                listOf(
                    LicenceCategoryUiModel("B", R.drawable.ic_licence_cat_b),
                    LicenceCategoryUiModel("BE", R.drawable.ic_licence_cat_be)
                )
            ),
            // medium vehicles
            LicenceCategoryGroupUiModel(
                stringProvider.getString(R.string.categories_group_medium_vehicles),
                listOf(
                    LicenceCategoryUiModel("C1", R.drawable.ic_licence_cat_c1),
                    LicenceCategoryUiModel("C1E", R.drawable.ic_licence_cat_c1e)
                )
            ),
            // large
            LicenceCategoryGroupUiModel(
                stringProvider.getString(R.string.categories_group_large_vehicles),
                listOf(
                    LicenceCategoryUiModel("C", R.drawable.ic_licence_cat_c),
                    LicenceCategoryUiModel("CE", R.drawable.ic_licence_cat_ce)
                )
            ),
            // mini buses
            LicenceCategoryGroupUiModel(
                stringProvider.getString(R.string.categories_group_minibuses),
                listOf(
                    LicenceCategoryUiModel("D1", R.drawable.ic_licence_cat_d1),
                    LicenceCategoryUiModel("D1E", R.drawable.ic_licence_cat_d1e)
                )
            ),
            // buses
            LicenceCategoryGroupUiModel(
                stringProvider.getString(R.string.categories_group_buses),
                listOf(
                    LicenceCategoryUiModel("D", R.drawable.ic_licence_cat_d),
                    LicenceCategoryUiModel("DE", R.drawable.ic_licence_cat_de)
                )
            ),
            // other vehicles
            LicenceCategoryGroupUiModel(
                stringProvider.getString(R.string.categories_group_other_vehicles),
                listOf(
                    LicenceCategoryUiModel("f"),
                    LicenceCategoryUiModel("G"),
                    LicenceCategoryUiModel("H"),
                    LicenceCategoryUiModel("k"),
                    LicenceCategoryUiModel("l"),
                    LicenceCategoryUiModel("M"),
                    LicenceCategoryUiModel("n")
                )
            )
        )
    }

    private fun DvlaUrls.toGuidanceLinks() = listOf(
        LicenceCategoryLinkUiModel(
            stringProvider.getString(R.string.licence_categories_link_add_categories),
            addLicenceCategories
        ),
        LicenceCategoryLinkUiModel(
            stringProvider.getString(R.string.licence_categories_link_weights),
            vehicleWeightExplained
        ),
        LicenceCategoryLinkUiModel(
            stringProvider.getString(R.string.licence_categories_link_compare),
            compareLicenceCategories
        )
    )
}
