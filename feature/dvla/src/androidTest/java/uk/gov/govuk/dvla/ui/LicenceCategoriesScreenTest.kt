package uk.gov.govuk.dvla.ui

import androidx.annotation.StringRes
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uk.gov.govuk.design.R as DesignR
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dvla.R
import uk.gov.govuk.dvla.ui.model.LicenceCategoriesUiModel

@RunWith(AndroidJUnit4::class)
class LicenceCategoriesScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val backContentDesc = getString(DesignR.string.content_desc_back)

    @Test
    fun back_button_is_focused_and_has_click_action() {
        composeTestRule.setContent {
            LicenceCategoriesScreen(
                onBack = {},
                onPageView = {},
                categories = LicenceCategoriesUiModel(
                    canDrive = listOf(),
                    provisionallyDrive = listOf(),
                    guidanceLinks = listOf()
                ),
                onCategoryInfoClick = { _, _ -> },
                onGuidanceLinkClick = { _, _ -> }
            )
        }

        composeTestRule
            .onNodeWithContentDescription(
                backContentDesc
            )
            .assertIsFocused()
            .assertHasClickAction()
    }

    @Test
    fun clicking_back_button_invokes_on_back_callback() {
        var backPressed = false

        composeTestRule.setContent {
            LicenceCategoriesScreen(
                onBack = { backPressed = true },
                onPageView = {},
                categories = LicenceCategoriesUiModel(
                    canDrive = listOf(),
                    provisionallyDrive = listOf(),
                    guidanceLinks = listOf()
                ),
                onCategoryInfoClick = { _, _ -> },
                onGuidanceLinkClick = { _, _ -> }
            )
        }

        composeTestRule
            .onNodeWithContentDescription(
                backContentDesc
            )
            .performClick()

        assertTrue(backPressed)
    }

    @Test
    fun given_showCannotDriveEmptyState_true_cannot_drive_empty_state_card_is_displayed() {
        composeTestRule.setContent {
            GovUkTheme {
                LicenceCategoriesScreen(
                    onBack = {},
                    onPageView = {},
                    categories = LicenceCategoriesUiModel(
                        canDrive = listOf(),
                        provisionallyDrive = listOf(),
                        guidanceLinks = listOf(),
                        showCannotDriveEmptyState = true
                    ),
                    onCategoryInfoClick = { _, _ -> },
                    onGuidanceLinkClick = { _, _ -> }
                )
            }
        }

        composeTestRule
            .onNodeWithText(getString(R.string.licence_categories_cannot_drive_empty_state))
            .assertIsDisplayed()
    }

    private fun getString(
        @StringRes id: Int
    ): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
