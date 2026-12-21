package uk.gov.govuk.dwp

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.data.remote.model.PaymentsQueryData
import uk.gov.govuk.dwp.ui.HistoricalPaymentsRoute
import uk.gov.govuk.dwp.ui.HistoricalPaymentsScreen

class HistoricalPaymentsScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun resolvesBenefitCodeAndShowsPaymentRowsAndGuidance() {
        var openedUrl: String? = null
        compose.setContent {
            GovUkTheme {
                HistoricalPaymentsRoute(
                    benefitCode = "DLA",
                    launchBrowser = { openedUrl = it },
                    onBack = {}
                )
            }
        }

        val paymentList = compose.onNode(hasScrollAction())
        compose.onNodeWithText("Payment history").assertIsDisplayed()
        compose.onNodeWithText("Your past Disability Living Allowance (DLA) payments.").assertIsDisplayed()
        compose.onNodeWithText("Usually every 4 weeks").assertIsDisplayed()
        paymentList.performScrollToNode(hasText("Date"))
        compose.onNodeWithText("Date").assertIsDisplayed()
        compose.onNodeWithText("Amount").assertIsDisplayed()

        paymentList.performScrollToNode(hasText("12 October 2026"))
        compose.onNodeWithText("12 October 2026").assertIsDisplayed()
        paymentList.performScrollToNode(hasText("22 September 2026"))
        compose.onNodeWithText("22 September 2026").assertIsDisplayed()
        assertPaymentVisible("Disability Living Allowance (DLA) guidance")
        compose.onNodeWithText("Disability Living Allowance (DLA) guidance").performClick()
        compose.runOnIdle { assertEquals("https://www.gov.uk/dla-disability-living-allowance-benefit", openedUrl) }
        compose.onNodeWithContentDescription("Page 1").assertDoesNotExist()
        compose.onNodeWithText("Previous").assertDoesNotExist()
        compose.onNodeWithText("Next").assertDoesNotExist()
    }

    @Test
    fun omitsBlankFrequencyAndUnavailableGuidance() {
        compose.setContent {
            GovUkTheme {
                HistoricalPaymentsRoute(benefitCode = "IB", launchBrowser = {}, onBack = {})
            }
        }

        compose.onNodeWithText("Your past Incapacity Benefit (IB) payments.").assertIsDisplayed()
        assertPaymentVisible("13 August 2026")
        compose.onNodeWithText("Incapacity Benefit (IB) guidance").assertDoesNotExist()
    }

    @Test
    fun numberedPageShowsItsRowsAndScrollsToTheTop() {
        val payments = payments("DLA", 13)
        showHistory(benefitCode = { "DLA" }, paymentHistory = { payments })

        val tableStart = compose.onNodeWithText("Date").getUnclippedBoundsInRoot().left
        val tableEnd = compose.onNodeWithText("Amount").getUnclippedBoundsInRoot().right
        assertPaymentVisible("13 October 2026")
        scrollToPage(3)
        val paginationStart = compose.onNodeWithText("Previous").getUnclippedBoundsInRoot().left
        val paginationEnd = compose.onNodeWithText("Next").getUnclippedBoundsInRoot().right
        assertEquals(((tableStart + tableEnd) / 2).value, ((paginationStart + paginationEnd) / 2).value, 1f)
        compose.onNodeWithContentDescription("Page 3").performClick()

        compose.onNodeWithText("Date").assertIsDisplayed()
        compose.onNodeWithText("1 October 2026").assertIsDisplayed()
        compose.onNodeWithText("13 October 2026").assertDoesNotExist()
    }

    @Test
    fun resetsToFirstPageWhenBenefitChanges() {
        val benefitCode = mutableStateOf("DLA")
        val payments = payments("DLA", 7) + payments("SP", 7)
        showHistory(benefitCode = { benefitCode.value }, paymentHistory = { payments })

        scrollToPage(2)
        compose.onNodeWithContentDescription("Page 2").performClick()
        compose.onNodeWithText("1 October 2026").assertIsDisplayed()

        compose.runOnIdle { benefitCode.value = "SP" }

        compose.onNodeWithText("7 October 2026").assertIsDisplayed()
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Page 1"))
        compose.onNodeWithContentDescription("Page 1").assertIsSelected()
    }

    @Test
    fun fallsBackToAvailablePageWhenPaymentHistoryShrinks() {
        val payments = mutableStateOf(payments("DLA", 7))
        showHistory(benefitCode = { "DLA" }, paymentHistory = { payments.value })

        scrollToPage(2)
        compose.onNodeWithContentDescription("Page 2").performClick()
        compose.onNodeWithText("1 October 2026").assertIsDisplayed()

        compose.runOnIdle { payments.value = payments.value.dropLast(1) }

        assertPaymentVisible("6 October 2026")
        assertPaymentVisible("Disability Living Allowance (DLA) guidance")
        compose.onNodeWithContentDescription("Page 1").assertDoesNotExist()
        compose.onNodeWithText("Previous").assertDoesNotExist()
        compose.onNodeWithText("Next").assertDoesNotExist()

        compose.runOnIdle { payments.value = emptyList() }
        assertPaymentVisible(compose.activity.getString(R.string.dwp_history_empty))
    }

    private fun showHistory(
        benefitCode: () -> String,
        paymentHistory: () -> List<PaymentsQueryData>
    ) {
        compose.setContent {
            GovUkTheme {
                val code = benefitCode()
                HistoricalPaymentsScreen(
                    benefitCode = code,
                    benefitName = if (code == "DLA") "Disability Living Allowance" else "State Pension",
                    benefitFrequency = "Usually every 4 weeks",
                    onUrlClick = {},
                    onBack = {},
                    paymentHistory = paymentHistory()
                )
            }
        }
    }

    private fun payments(
        benefitCode: String,
        count: Int
    ): List<PaymentsQueryData> {
        val sample = PaymentsQueryData(
            deductionAmount = "0",
            awardAmount = "150.00",
            benefitName = if (benefitCode == "DLA") "Disability Living Allowance" else "State Pension",
            benefitShortName = benefitCode,
            amount = "150.00",
            status = "PAID",
            dueDate = "2026-10-01",
            translatedDueDate = "1 October 2026"
        )
        return (1..count).map { day ->
            sample.copy(
                dueDate = "2026-10-${day.toString().padStart(2, '0')}",
                translatedDueDate = "$day October 2026"
            )
        }
    }

    private fun scrollToPage(
        page: Int
    ) {
        compose.onNode(hasScrollAction()).performScrollToNode(hasContentDescription("Page $page"))
    }

    private fun assertPaymentVisible(
        text: String
    ) {
        compose.onNode(hasScrollAction()).performScrollToNode(hasText(text))
        compose.onNodeWithText(text).assertIsDisplayed()
    }
}
