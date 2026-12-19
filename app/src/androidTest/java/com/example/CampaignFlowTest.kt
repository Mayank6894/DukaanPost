package com.example

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.Assume.assumeTrue

@RunWith(AndroidJUnit4::class)
class CampaignFlowTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun waitForStep(n: Int) {
        ui.waitUntil(timeoutMillis=10000) {
            ui.onAllNodes(hasTestTag("campaign_step").and(hasText("Step $n of 5",substring=true))).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun onboardingFormatSaveNewResumeAndRecreate() {
        assumeTrue(BuildConfig.OFFLINE_PREVIEW)
        ui.waitUntil(timeoutMillis = 20000) {
            ui.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty() ||
                ui.onAllNodesWithTag("nav_studio").fetchSemanticsNodes().isNotEmpty()
        }
        if(ui.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty()) {
            ui.onNodeWithText("Skip").performClick()
        }
        ui.onNodeWithTag("nav_studio").performClick()
        ui.onNodeWithText("New", substring=false).performScrollTo().performClick()
        ui.onNodeWithTag("offer_prompt_input").performScrollTo().performTextReplacement("QA Cotton shirt 499")
        ui.activityRule.scenario.onActivity { activity ->
            WindowCompat.getInsetsController(activity.window, activity.window.decorView).hide(WindowInsetsCompat.Type.ime())
        }
        ui.waitForIdle()
        ui.onNodeWithText("Format details").performScrollTo().performClick()
        ui.onNodeWithText("Use suggestion").assertExists().performClick()
        ui.onNodeWithTag("offer_prompt_input").assertTextContains("• QA Cotton shirt 499")
        ui.onNodeWithText("Next",substring=false).performScrollTo().performClick()
        waitForStep(2)
        ui.onNodeWithText("Save Draft",substring=false).performScrollTo().performClick()
        ui.onNodeWithText("New campaign",substring=false).performScrollTo().performClick()
        waitForStep(1)
        ui.onNodeWithTag("offer_prompt_input").assert(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.EditableText, androidx.compose.ui.text.AnnotatedString("")))
        ui.onNodeWithText("Drafts",substring=false).performScrollTo().performClick()
        // This fresh emulator starts with a single content-bearing draft.
        ui.onNodeWithText("Resume",substring=false).performScrollTo().performClick()
        waitForStep(2)
        ui.activityRule.scenario.recreate()
        ui.waitUntil(timeoutMillis=15000) {
            ui.onAllNodesWithText("Step 2 of 5",substring=true).fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Back",substring=false).performScrollTo().performClick()
        ui.onNodeWithTag("offer_prompt_input").assertTextContains("• QA Cotton shirt 499")
    }
}
