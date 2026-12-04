package uk.gov.govuk.dwp

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.ui.HistoricalPaymentsScreen
import uk.gov.govuk.dwp.util.historicalPayments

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
        compose.onNodeWithText("Your past Disability Living Allowance (DLA) payments.", substring = true).assertIsDisplayed()
        paymentList.performScrollToNode(hasText("Date"))
        compose.onNodeWithText("Date").assertIsDisplayed()
        compose.onNodeWithText("Amount").assertIsDisplayed()

        paymentList.performScrollToNode(hasText("12 October 2026"))
        compose.onNodeWithText("12 October 2026").assertIsDisplayed()
        paymentList.performScrollToNode(hasText("22 September 2026"))
        compose.onNodeWithText("22 September 2026").assertIsDisplayed()
        assertPaymentVisible("Disability Living Allowance (DLA) guidance")
        compose.onNodeWithContentDescription("Page 1").assertDoesNotExist()
        compose.onNodeWithText("Previous").assertDoesNotExist()
        compose.onNodeWithText("Next").assertDoesNotExist()
    }

    @Test
    fun jumpsToNumberedPagesAndResetsWhenBenefitChanges() {
        val benefitCode = mutableStateOf("DLA")
        val sample = historicalPayments().data.first()
        val payments = (1..13).map { day ->
            sample.copy(dueDate = "2026-10-${day.toString().padStart(2, '0')}", translatedDueDate = "$day October 2026")
        } + (1..7).map { day ->
            sample.copy(benefitShortName = "SP", dueDate = "2026-11-0$day", translatedDueDate = "$day November 2026")
        }
        val paymentHistory = mutableStateOf(payments)

        compose.setContent {
            GovUkTheme {
                HistoricalPaymentsScreen(
                    benefitCode = benefitCode.value,
                    benefitName = if (benefitCode.value == "DLA") "Disability Living Allowance" else "State Pension",
                    frequency = "Usually every 4 weeks",
                    onUrlClick = {},
                    onBack = {},
                    paymentHistory = paymentHistory.value
                )
            }
        }

        val tableStart = compose.onNodeWithText("Date").getUnclippedBoundsInRoot().left
        val tableEnd = compose.onNodeWithText("Amount").getUnclippedBoundsInRoot().right
        (13 downTo 8).forEach { assertPaymentVisible("$it October 2026") }
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Page 3"))
        val paginationStart = compose.onNodeWithText("Previous").getUnclippedBoundsInRoot().left
        val paginationEnd = compose.onNodeWithText("Next").getUnclippedBoundsInRoot().right
        assertEquals(((tableStart + tableEnd) / 2).value, ((paginationStart + paginationEnd) / 2).value, 1f)
        compose.onNodeWithText("Previous").assertIsNotEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Next").assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        compose.onNodeWithContentDescription("Page 1").assertIsSelected()
        compose.onNodeWithContentDescription("Page 3")
            .assert(hasText("3"))
            .assertIsNotSelected()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        compose.onNodeWithText("Date").assertIsDisplayed()
        compose.onNodeWithText("1 October 2026").assertIsDisplayed()
        compose.onNodeWithText("13 October 2026").assertDoesNotExist()
        compose.onNodeWithContentDescription("Page 3").assertIsSelected()
        compose.onNodeWithText("Next").assertIsNotEnabled()
        compose.onNodeWithText("Previous").assertIsEnabled().performClick()

        compose.onNodeWithText("Date").assertIsDisplayed()
        (7 downTo 2).forEach { assertPaymentVisible("$it October 2026") }
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Page 2"))
        compose.onNodeWithContentDescription("Page 2").assertIsSelected()
        compose.onNodeWithContentDescription("Page 1").assertIsNotSelected().performClick()
        compose.onNodeWithText("13 October 2026").assertIsDisplayed()

        assertPaymentVisible("Next")
        compose.onNodeWithText("Next").performClick()
        compose.onNodeWithText("Date").assertIsDisplayed()
        compose.onNodeWithText("7 October 2026").assertIsDisplayed()

        compose.runOnIdle { benefitCode.value = "SP" }
        compose.onNodeWithText("7 November 2026").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Page 2"))
        compose.onNodeWithContentDescription("Page 1").assertIsSelected()
        compose.onNodeWithContentDescription("Page 2").assertIsNotSelected().performClick()
        assertPaymentVisible("1 November 2026")

        compose.runOnIdle { paymentHistory.value = payments.dropLast(1) }
        assertPaymentVisible("6 November 2026")
        assertPaymentVisible("State Pension (SP) guidance")
        compose.onNodeWithContentDescription("Page 1").assertDoesNotExist()
        compose.onNodeWithText("Previous").assertDoesNotExist()
        compose.onNodeWithText("Next").assertDoesNotExist()

        compose.runOnIdle { paymentHistory.value = emptyList() }
        assertPaymentVisible(compose.activity.getString(R.string.dwp_history_empty))
        compose.onNodeWithContentDescription("Page 1").assertDoesNotExist()
    }

    private fun assertPaymentVisible(
        text: String
    ) {
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(text))
        compose.onNodeWithText(text).assertIsDisplayed()
    }
}
