package uk.gov.govuk.dwp

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import org.junit.Rule
import org.junit.Test
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.ui.HistoricalPaymentsScreen

class HistoricalPaymentsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun showsSelectedBenefitAndItsPaymentRows() {
        compose.setContent {
            GovUkTheme {
                HistoricalPaymentsScreen(
                    benefitCode = "DLA",
                    benefitName = "Disability Living Allowance",
                    frequency = "Usually every 4 weeks",
                    onUrlClick = {},
                    onBack = {}
                )
            }
        }

        val paymentList = compose.onNode(hasScrollAction())
        compose.onNodeWithText("Payment history").assertIsDisplayed()
        paymentList.performScrollToNode(hasText("Disability Living Allowance (DLA)", substring = true))
        compose.onNodeWithText("Disability Living Allowance (DLA)", substring = true).assertIsDisplayed()
        paymentList.performScrollToNode(hasText("Date"))
        compose.onNodeWithText("Date").assertIsDisplayed()
        compose.onNodeWithText("Amount").assertIsDisplayed()

        paymentList.performScrollToNode(hasText("12 October 2026"))
        compose.onNodeWithText("12 October 2026").assertIsDisplayed()
        paymentList.performScrollToNode(hasText("22 September 2026"))
        compose.onNodeWithText("22 September 2026").assertIsDisplayed()
    }
}
