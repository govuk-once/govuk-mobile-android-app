package uk.gov.govuk.dwp

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.ui.PaymentHistoryPagination

class PaymentHistoryPaginationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun selectsNumberedAndAdjacentPages() {
        val currentPage = mutableIntStateOf(0)
        compose.setContent {
            GovUkTheme {
                PaymentHistoryPagination(
                    pageCount = 3,
                    currentPage = currentPage.intValue,
                    onPageSelected = { currentPage.intValue = it }
                )
            }
        }

        val previous = compose.onNodeWithText("Previous")
        val next = compose.onNodeWithText("Next")
        val firstPage = compose.onNodeWithContentDescription("Page 1")
        val secondPage = compose.onNodeWithContentDescription("Page 2")
        val lastPage = compose.onNodeWithContentDescription("Page 3")

        previous.assertIsNotEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        next.assertIsEnabled().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        firstPage.assertIsSelected()
        lastPage.assert(hasText("3")).assertIsNotSelected()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performClick()

        lastPage.assertIsSelected()
        next.assertIsNotEnabled()
        previous.assertIsEnabled().performClick()

        secondPage.assertIsSelected()
        firstPage.assertIsNotSelected().performClick()
        firstPage.assertIsSelected()
        next.performClick()
        secondPage.assertIsSelected()
    }
}
