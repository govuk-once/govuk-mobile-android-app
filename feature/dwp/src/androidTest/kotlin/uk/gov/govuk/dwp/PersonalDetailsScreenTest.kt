package uk.gov.govuk.dwp

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.ui.CurrentPaymentsScreen
import uk.gov.govuk.dwp.ui.PersonalDetailsScreen
import uk.gov.govuk.dwp.ui.model.PersonalDetailsUiModel

class PersonalDetailsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun currentPaymentsShowsNameAndOpensPersonalDetails() {
        var clicked = false
        compose.setContent {
            GovUkTheme {
                CurrentPaymentsScreen(
                    onPaymentHistoryClick = {},
                    personalDetailsName = "Jane Doe",
                    onPersonalDetailsClick = { clicked = true },
                    onUrlClick = null
                )
            }
        }

        compose.onNodeWithText("Personal details").assertIsDisplayed()
        compose.onNodeWithText("Jane Doe").assertIsDisplayed()
        compose.onNodeWithText("View your personal details").performClick()
        compose.runOnIdle { assertTrue(clicked) }
    }

    @Test
    fun detailsShowsAvailableFieldsAndOmitsUnavailableFields() {
        compose.setContent {
            GovUkTheme {
                PersonalDetailsScreen(
                    details = PersonalDetailsUiModel(
                        name = "Jane Doe",
                        dateOfBirth = "5 January 1978",
                        address = listOf("101 Street", "London", "SE23 6FH"),
                        email = "jane.doe@example.com"
                    ),
                    onBack = {}
                )
            }
        }

        compose.onNodeWithText("Personal details").assertIsDisplayed()
        compose.onNodeWithText("Full name").assertIsDisplayed()
        compose.onNodeWithText("Jane Doe").assertIsDisplayed()
        compose.onNodeWithText("5 January 1978").assertIsDisplayed()
        compose.onNodeWithText("101 Street\nLondon\nSE23 6FH").assertIsDisplayed()
        compose.onNodeWithText("jane.doe@example.com").assertIsDisplayed()
        compose.onNodeWithText("National Insurance number").assertDoesNotExist()
        compose.onNodeWithText("Mobile phone").assertDoesNotExist()
    }
}
