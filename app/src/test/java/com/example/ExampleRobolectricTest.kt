package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.KumiGeminiConsoleScreen
import com.example.ui.screens.SumarioScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.KumiGeminiViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun readAppNameFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Kumi Aleph", appName)
    }

    @Test
    fun evidenceScreenShowsKumiGeminiCardAndTopRightIcon() {
        var openedFromCard = 0
        composeTestRule.setContent {
            MyApplicationTheme {
                SumarioScreen(onOpenKumiGemini = { openedFromCard++ })
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("top_bar_kumi_gemini_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("evidence_kumi_gemini_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("evidence_open_kumi_gemini_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, openedFromCard)
    }

    @Test
    fun dashboardScreenShowsTopRightKumiGeminiIcon() {
        var opened = false
        composeTestRule.setContent {
            MyApplicationTheme {
                DashboardScreen(
                    onNavigateToQrScanner = {},
                    onNavigateToKumiGemini = { opened = true }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("top_bar_kumi_gemini_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(opened)
    }

    @Test
    fun consoleScreenExecutesLocalCheckAndExportsJson() {
        val vm = KumiGeminiViewModel()
        composeTestRule.setContent {
            MyApplicationTheme {
                KumiGeminiConsoleScreen(viewModel = vm, onBack = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kumi_gemini_console_list")
            .performScrollToNode(hasTestTag("kumi_prompt_input"))
        composeTestRule.onNodeWithTag("kumi_prompt_input").performTextInput("Auditar Cantor m=167")
        composeTestRule.onNodeWithTag("kumi_gemini_console_list")
            .performScrollToNode(hasTestTag("kumi_execute_button"))
        composeTestRule.onNodeWithTag("kumi_execute_button").performClick()
        composeTestRule.waitForIdle()
        assertTrue(vm.uiState.value.lastAuditJson.contains("\"api_key_embedded\": false"))
    }

    @Test
    fun consoleScreenBlocksCredentialAndShowsBanner() {
        val vm = KumiGeminiViewModel()
        val syntheticKey = "AIza" + "SyUnitTestBlockedSecretKey1234567890"
        composeTestRule.setContent {
            MyApplicationTheme {
                KumiGeminiConsoleScreen(viewModel = vm, onBack = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kumi_gemini_console_list")
            .performScrollToNode(hasTestTag("kumi_prompt_input"))
        composeTestRule.onNodeWithTag("kumi_prompt_input").performTextInput("token $syntheticKey")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("kumi_gemini_console_list")
            .performScrollToNode(hasTestTag("credential_block_banner"))
        composeTestRule.onNodeWithTag("credential_block_banner").assertIsDisplayed()
    }
}
