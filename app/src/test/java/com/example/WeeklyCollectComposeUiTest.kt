package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.CloudBackupPrefs
import com.example.data.local.WeeklyCollectDatabase
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class WeeklyCollectComposeUiTest {

    private val composeRule = createAndroidComposeRule<MainActivity>()

    private val cleanDbRule = object : ExternalResource() {
        override fun before() {
            resetDatabaseSingleton()
        }

        override fun after() {
            resetDatabaseSingleton()
        }
    }

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(cleanDbRule).around(composeRule)

    private fun resetDatabaseSingleton() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // The lifecycle library caches the default AndroidViewModelFactory (and with it the
        // FIRST test's Application) in a static. Clear it so each test's ViewModel uses this
        // test's Application, whose prefs and database are reset below.
        ViewModelProvider.AndroidViewModelFactory::class.java.getDeclaredField("_instance").apply {
            isAccessible = true
            set(null, null)
        }
        val field = WeeklyCollectDatabase::class.java.getDeclaredField("INSTANCE")
        field.isAccessible = true
        (field.get(null) as? WeeklyCollectDatabase)?.close()
        field.set(null, null)
        context.deleteDatabase("weekly_collect_db")
        context.getSharedPreferences("weekly_collect_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        // Google Drive settings (signed-in account etc.) must not leak between tests
        context.getSharedPreferences(CloudBackupPrefs.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    private fun waitForSeededApp() {
        // Fresh install shows the welcome screen first; tests use the demo data
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("welcome_demo_data_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("welcome_demo_data_button").performScrollTo().performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("home_lazy_column").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("kpi_total_customers"))
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithText("14 active accounts").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    @Test
    fun freshInstall_showsWelcome_andStartFreshOpensEmptyApp() {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("welcome_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("welcome_restore_button").assertIsDisplayed()
        composeRule.onNodeWithTag("welcome_start_fresh_button").performScrollTo().performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("nav_customers").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_customers").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Sita", substring = true).fetchSemanticsNodes().isEmpty() &&
                composeRule.onAllNodesWithTag("welcome_screen").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun demoMode_offersExitDemoNotSignIn_andExitReturnsToWelcome() {
        waitForSeededApp()
        composeRule.onNodeWithTag("nav_more").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("demo_mode_notice").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(composeRule.onAllNodesWithTag("more_sign_in_button").fetchSemanticsNodes().isEmpty())

        composeRule.onNodeWithTag("exit_demo_button").performClick()
        composeRule.onNodeWithTag("confirm_exit_demo_button").performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("welcome_screen").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun startFresh_moreScreenShowsSignIn_thenSignOutOnceSignedIn() {
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("welcome_start_fresh_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("welcome_start_fresh_button").performScrollTo().performClick()
        composeRule.waitUntil(10_000) {
            composeRule.onAllNodesWithTag("nav_more").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("nav_more").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("google_account_email").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("google_account_email").assertTextContains("Not signed in")
        composeRule.onNodeWithTag("more_sign_in_button").assertIsDisplayed()

        CloudBackupPrefs(ApplicationProvider.getApplicationContext()).setAccount("agent@example.com")
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("more_sign_out_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("google_account_email").assertTextContains("agent@example.com")
        composeRule.onNodeWithTag("more_sign_out_button").performClick()
        composeRule.onNodeWithText("Sign out of this phone?").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Sign out of this phone?").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun homeMyBusinessOpensProfileSummaryWithAmountsHidden() {
        waitForSeededApp()
        composeRule.onNodeWithTag("kpi_my_business").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithTag("agent_money_summary").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("agent_profit_earned").performScrollTo().assertTextContains("••••", substring = true)
        composeRule.onNodeWithTag("agent_money_toggle").performClick()
        composeRule.onNodeWithTag("agent_profit_earned").assertTextContains("₹", substring = true)
        composeRule.onAllNodesWithText("••••", substring = true).fetchSemanticsNodes().let { nodes ->
            assert(nodes.none { it.config.toString().contains("agent_profit_earned") })
        }
    }

    @Test
    fun homeDashboardsAgendaAndMoreNavigationFlows_workCorrectly() {
        waitForSeededApp()

        // Home: Switch Today -> Weekly -> Monthly dashboards & verify charts
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("dashboard_tab_weekly"))
        composeRule.onNodeWithTag("dashboard_tab_weekly").performClick()
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("weekly_collection_chart"))
        composeRule.onNodeWithTag("weekly_collection_chart").assertIsDisplayed()

        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("dashboard_tab_monthly"))
        composeRule.onNodeWithTag("dashboard_tab_monthly").performClick()
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("monthly_collection_chart"))
        composeRule.onNodeWithTag("monthly_collection_chart").assertIsDisplayed()

        // Navigate directly to Monthly Report from Home, test prev/next month, then re-tap More tab to reset to More Hub
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_open_monthly_report_button"))
        composeRule.onNodeWithTag("home_open_monthly_report_button").performClick()
        composeRule.onNodeWithText("Monthly Report").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Previous month").performClick()
        composeRule.onNodeWithContentDescription("Next month").performClick()

        composeRule.onNodeWithTag("nav_more").performClick()
        composeRule.onNodeWithTag("more_settings").assertIsDisplayed()
        composeRule.onNodeWithTag("more_backup").assertIsDisplayed()
        composeRule.onNodeWithTag("more_profile").assertIsDisplayed()

        // Agenda: Test Monday-Sunday tabs, status filters, and Jump to Today
        composeRule.onNodeWithTag("nav_agenda").performClick()
        composeRule.onNodeWithTag("agenda_day_tab_mon").performClick()
        composeRule.onNodeWithText("Monday Target").assertIsDisplayed()
        composeRule.onNodeWithTag("agenda_day_tab_sun").performClick()
        composeRule.onNodeWithText("Sunday Target").assertIsDisplayed()

        composeRule.onNodeWithTag("agenda_filter_overdue").performClick()
        composeRule.onNodeWithTag("agenda_filter_all").performClick()

        if (composeRule.onAllNodesWithText("Jump to Today").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithTag("agenda_jump_today_button").performClick()
            composeRule.onNodeWithText("Today").assertIsDisplayed()
        }
    }

    @Test
    fun customerFormsMultiAccountCalculationsAndDetailNavigation_workEndToEnd() {
        waitForSeededApp()

        // Quick Add Customer from Home + validate blank submission error
        composeRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("quick_add_customer_button"))
        composeRule.onNodeWithTag("quick_add_customer_button").performClick()
        composeRule.onNodeWithTag("save_customer_button").performScrollTo().performClick()
        composeRule.onNodeWithText("Please enter the Customer ID (as written in your book).").performScrollTo().assertIsDisplayed()

        // Fill valid customer form with ₹20,000 finance -> verifies ₹1,200 / wk auto-calculation
        composeRule.onNodeWithTag("customer_code_input").performScrollTo().performTextInput("201")
        composeRule.onNodeWithTag("first_name_input").performScrollTo().performTextInput("Arvind")
        composeRule.onNodeWithTag("last_name_input").performScrollTo().performTextInput("Kulkarni")
        composeRule.onNodeWithTag("phone_input").performScrollTo().performTextInput("9876512345")
        composeRule.onNodeWithTag("aadhaar_input").performScrollTo().performTextInput("123456789012")
        composeRule.onNodeWithTag("place_input").performScrollTo().performTextInput("MG Road Market")
        composeRule.onNodeWithTag("customer_initial_principal_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("customer_initial_principal_input").performTextInput("20000")
        composeRule.onNodeWithText("₹1,200 / wk").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("save_customer_button").performScrollTo().performClick()

        // Switch to Customers tab & search for newly saved customer
        composeRule.onNodeWithTag("nav_customers").performClick()
        composeRule.onNodeWithTag("customer_search_input").performTextInput("Arvind")
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Arvind Kulkarni").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Arvind Kulkarni").performClick()

        // Customer Detail: verify Aadhaar visibility toggle, add a 2nd account (₹30,000 -> ₹1,800/wk)
        composeRule.onNodeWithTag("toggle_aadhaar_visibility_button").performClick()
        composeRule.onNodeWithText("1234 5678 9012").assertIsDisplayed()

        composeRule.onNodeWithTag("customer_detail_list")
            .performScrollToNode(hasTestTag("add_finance_account_button"))
        composeRule.onNodeWithTag("add_finance_account_button").performClick()
        composeRule.onNodeWithTag("account_label_input").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("account_label_input").performTextInput("Secondary Shop")
        composeRule.onNodeWithTag("account_principal_preset_30000").performScrollTo().performClick()
        composeRule.onNodeWithText("₹1,800 / wk").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("account_day_chip_fri").performScrollTo().performClick()
        composeRule.onNodeWithTag("save_account_button").performScrollTo().performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Finance Accounts (2)").fetchSemanticsNodes().isNotEmpty()
        }

        // Navigate back from CustomerDetail -> Agenda -> Customers -> verify Customers list displays cleanly
        composeRule.onNodeWithTag("customer_detail_back_button").performClick()
        composeRule.onNodeWithTag("add_customer_button").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_agenda").performClick()
        composeRule.onNodeWithTag("nav_customers").performClick()
        composeRule.onNodeWithTag("add_customer_button").assertIsDisplayed()
    }

    @Test
    fun collectionsFormSettingsProfileAndJsonBackupDialogs_workEndToEnd() {
        waitForSeededApp()

        // Collections tab: validate zero-amount rejection, then record partial UPI payment
        composeRule.onNodeWithTag("nav_collections").performClick()
        composeRule.onNodeWithTag("collections_amount_input").performTextClearance()
        composeRule.onNodeWithTag("collections_amount_input").performTextInput("0")
        composeRule.onNodeWithTag("collections_list")
            .performScrollToNode(hasTestTag("collections_save_payment_button"))
        composeRule.onNodeWithTag("collections_save_payment_button").performClick()
        composeRule.onNodeWithText("Enter a valid payment amount.").assertIsDisplayed()

        composeRule.onNodeWithTag("collections_list")
            .performScrollToNode(hasTestTag("collections_quick_half"))
        composeRule.onNodeWithTag("collections_quick_half").performClick()
        composeRule.onNodeWithTag("collections_method_upi").performClick()
        composeRule.onNodeWithTag("collections_list")
            .performScrollToNode(hasTestTag("collections_save_payment_button"))
        composeRule.onNodeWithTag("collections_save_payment_button").performClick()

        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("Payment History", substring = true).fetchSemanticsNodes().isNotEmpty()
        }

        // More -> Settings
        composeRule.onNodeWithTag("nav_more").performClick()
        composeRule.onNodeWithTag("more_settings").performClick()
        composeRule.onNodeWithTag("settings_weeks_24").performClick()
        composeRule.onNodeWithTag("settings_method_upi").performClick()
        composeRule.onNodeWithTag("more_settings_list")
            .performScrollToNode(hasTestTag("save_settings_button"))
        composeRule.onNodeWithTag("save_settings_button").performClick()
        composeRule.onNodeWithTag("more_subview_back").performClick()

        // More -> Profile
        composeRule.onNodeWithTag("more_profile").performClick()
        composeRule.onNodeWithTag("more_profile_list")
            .performScrollToNode(hasTestTag("profile_name_input"))
        composeRule.onNodeWithTag("profile_name_input").performTextClearance()
        composeRule.onNodeWithTag("profile_name_input").performTextInput("Rohan Deshmukh")
        composeRule.onNodeWithTag("more_profile_list")
            .performScrollToNode(hasTestTag("save_profile_button"))
        composeRule.onNodeWithTag("save_profile_button").performClick()
        composeRule.onNodeWithTag("more_profile_list")
            .performScrollToNode(hasTestTag("profile_name_input"))
        composeRule.onNodeWithTag("profile_name_input").assertTextContains("Rohan Deshmukh")
        composeRule.onNodeWithTag("more_subview_back").performClick()

        // More -> Backup & Restore: Save Snapshot, View/Copy JSON preview, Paste JSON validation
        composeRule.onNodeWithTag("more_backup").performClick()
        composeRule.onNodeWithTag("more_backup_list")
            .performScrollToNode(hasTestTag("save_snapshot_button"))
        composeRule.onNodeWithTag("save_snapshot_button").performClick()

        // Scroll past the JSON row so it is not under a queued snackbar at the bottom edge
        composeRule.onNodeWithTag("more_backup_list")
            .performScrollToNode(hasTestTag("reset_sample_data_button"))
        composeRule.onNodeWithTag("preview_json_button").performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("JSON Backup Preview").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Close").performClick()

        composeRule.onNodeWithTag("more_backup_list")
            .performScrollToNode(hasTestTag("paste_json_restore_button"))
        composeRule.onNodeWithTag("paste_json_restore_button").performClick()
        composeRule.onNodeWithText("Restore from JSON").assertIsDisplayed()
        composeRule.onNodeWithTag("paste_json_input").performTextInput("{\"bad\":true}")
        composeRule.onNodeWithText("Invalid WeeklyCollect JSON format").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_paste_restore_button").assertIsNotEnabled()
        composeRule.onNodeWithText("Cancel").performClick()
    }
}
