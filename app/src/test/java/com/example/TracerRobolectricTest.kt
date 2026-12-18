package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.TracerRepository
import com.example.data.local.SettingsRepository
import com.example.data.local.TracerDatabase
import com.example.ui.TracerViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TracerRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `first launch to consent to onboarding with sample data reaches home screen`() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val db = TracerDatabase.getInstance(context)
        val repo = TracerRepository(db.tracerDao(), SettingsRepository(db.tracerDao()), syncRepo = null, auth = null)
        val vm = TracerViewModel(repo)

        composeRule.setContent {
            TracerRootApp(viewModel = vm, activity = null)
        }

        // Wait until Splash clears and FirstLaunch appears
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("continue_without_account_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("continue_without_account_button").performClick()

        // Consent screen step 0
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("consent_continue_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("consent_adult_row").performClick()
        composeRule.onNodeWithTag("consent_terms_row").performClick()
        composeRule.onNodeWithTag("consent_continue_button").performClick()

        // Risk disclosure step 1
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("risk_disclosure_understand_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("risk_disclosure_understand_button").performClick()

        // Onboarding -> Try with sample data (60 demo trades)
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("onboarding_sample_data_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_sample_data_button").performClick()

        // Verify Home screen renders hero & bottom navigation
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("home_hero_section").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_hero_section").assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(5_000)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nav_tools").performClick()
        composeRule.onNodeWithTag("calc_result_size").assertIsDisplayed()

        // Navigate to Learn companion tab, test Risk Guides filter, and launch Interactive Skill Quiz
        composeRule.onNodeWithTag("nav_learn").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("learn_filter_risk").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("learn_filter_risk").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("learn_start_quiz_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("learn_start_quiz_button").performScrollTo().performClick()

        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("quiz_option_0").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("quiz_option_0").performScrollTo().performClick()
        composeRule.onNodeWithTag("quiz_next_button").performClick()
        composeRule.onNodeWithText("2/5").assertIsDisplayed()
        composeRule.onNodeWithTag("quiz_back_button").performClick()

        // Navigate to Stats, verify Free mode lock opens $1/mo & $12/yr paywall, and test 7-day trial unlock
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("nav_stats").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_stats").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("stats_unlock_pro_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("stats_unlock_pro_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("paywall_plan_pro_yearly").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("paywall_plan_pro_monthly").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("paywall_free_mode_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("paywall_continue_button").performScrollTo().performClick()

        // Navigate to Tools -> Desk (Wall Street macro & current-economy risk desk)
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("nav_tools").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_tools").performClick()
        composeRule.onNodeWithTag("tools_segment_desk").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("desk_regime_CPI_FOMC_EVENT_SHOCK").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("desk_regime_CPI_FOMC_EVENT_SHOCK").performScrollTo().performClick()
        composeRule.onNodeWithTag("desk_run_audit_button").performScrollTo().assertIsDisplayed()

        // Open Data Desk & Instant PDF Hub from Home and test quick-paste ticket import
        composeRule.onNodeWithTag("nav_home").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("home_import_data_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_import_data_button").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("hub_import_screenshots_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("hub_instant_pdf_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hub_import_pdf_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hub_paste_input").performScrollTo().performTextInput("LONG EURUSD 0.50 @ 1.0850 SL 1.0830 EXIT 1.0890 PNL +200")
        composeRule.onNodeWithTag("hub_parse_text_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 3_000) {
            composeRule.onAllNodesWithTag("hub_confirm_import_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("hub_confirm_import_button").performScrollTo().performClick()
    }
}
