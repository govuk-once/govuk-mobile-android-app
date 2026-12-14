package uk.gov.govuk.dwp

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uk.gov.govuk.design.ui.theme.GovUkTheme
import uk.gov.govuk.dwp.ui.BenefitsTab
import uk.gov.govuk.dwp.ui.BenefitsToggleSwitch

@RunWith(AndroidJUnit4::class)
class BenefitsToggleSwitchTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun announcesSelectionWhenSwitchingBetweenBenefitsTabs() {
        compose.setContent {
            GovUkTheme {
                var selectedTab by rememberSaveable { mutableStateOf(BenefitsTab.YOUR_BENEFITS) }
                BenefitsToggleSwitch(selectedTab = selectedTab, onTabSelected = { selectedTab = it })
            }
        }

        compose.onNodeWithContentDescription("Your benefits, Selected").assertIsDisplayed()
        compose.onNodeWithContentDescription("Other benefits").performClick()

        compose.onNodeWithContentDescription("Other benefits, Selected").assertIsDisplayed()
        compose.onNodeWithContentDescription("Your benefits").performClick()

        compose.onNodeWithContentDescription("Your benefits, Selected").assertIsDisplayed()
        compose.onNodeWithContentDescription("Other benefits").assertIsDisplayed()
    }
}
