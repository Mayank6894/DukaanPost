package com.example

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.aiconnect.AiHandoff
import com.example.aiconnect.IncomingShare
import com.example.local.LocalWorkspace
import java.io.File
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AiConnectFlowTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    private fun hideKeyboard() { ui.activityRule.scenario.onActivity { activity -> WindowCompat.getInsetsController(activity.window,activity.window.decorView).hide(WindowInsetsCompat.Type.ime()) };ui.waitForIdle() }
    private fun waitFor(tag:String) { ui.waitUntil(15000) { ui.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() } }
    private fun step(n:Int) {ui.waitUntil(10000){ui.onAllNodes(hasTestTag("campaign_step").and(hasText("Step $n of 5",substring=true))).fetchSemanticsNodes().isNotEmpty()}}
    @After fun cleanup() { if(BuildConfig.OFFLINE_PREVIEW) ui.activityRule.scenario.onActivity {LocalWorkspace(it,"offline-preview").clear()} }
    @Test fun contentImportReviewAndGalleryShareIntents() {
        Assume.assumeTrue(BuildConfig.OFFLINE_PREVIEW)
        ui.waitUntil(20000){ui.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty()||ui.onAllNodesWithTag("nav_studio").fetchSemanticsNodes().isNotEmpty()}
        if(ui.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty())ui.onNodeWithText("Skip").performClick()
        ui.onNodeWithTag("nav_studio").performClick();ui.onNodeWithText("New",substring=false).performScrollTo().performClick()
        ui.onNodeWithTag("offer_prompt_input").performScrollTo().performTextReplacement("QA shirt 499")
        hideKeyboard();ui.onNodeWithTag("ai_connect_brief").performScrollTo().performClick();waitFor("ai_brief_raw")
        ui.onNodeWithTag("ai_brief_raw").performScrollTo().performTextReplacement("QA blue shirt 499")
        hideKeyboard();ui.onNodeWithTag("ai_brief_review").performScrollTo().performClick();ui.onNodeWithTag("ai_brief_apply").performScrollTo().performClick()
        ui.onNodeWithTag("offer_prompt_input").assertTextContains("QA blue shirt 499")
        ui.onNodeWithText("Next",substring=false).performScrollTo().performClick();step(2)
        ui.onNodeWithTag("ai_connect_gallery").performScrollTo().performClick();ui.onNodeWithTag("ai_apply_photos").performScrollTo().assertIsNotEnabled();ui.onNodeWithTag("ai_close").performClick()
        // Send an actual Android content URI through the same intake used by Gallery/ChatGPT.
        ui.activityRule.scenario.onActivity { a ->
            val dir=File(a.cacheDir,"posters").apply{mkdirs()};val source=File(dir,"ai-qa.png")
            Bitmap.createBitmap(40,40,Bitmap.Config.ARGB_8888).apply {eraseColor(Color.BLUE);source.outputStream().use{compress(Bitmap.CompressFormat.PNG,100,it)};recycle()}
            val handoff=AiHandoff.prepareIntent(a,"test prompt",listOf(source));assertEquals("test prompt",handoff.getStringExtra(Intent.EXTRA_TEXT));assertEquals(Intent.ACTION_SEND,handoff.action);assertNotNull(handoff.clipData);assertTrue(handoff.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION!=0)
            val uri=FileProvider.getUriForFile(a,"${a.packageName}.fileprovider",source)
            val share=Intent(Intent.ACTION_SEND).setClass(a,MainActivity::class.java).setType("image/png").putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            assertEquals(1,IncomingShare.from(share)?.images?.size);a.startActivity(share)
        }
        waitFor("ai_incoming_confirm");ui.onNodeWithTag("ai_incoming_confirm").performScrollTo().performClick();step(2)
        ui.waitUntil(20000){ui.onAllNodesWithText("AI Gallery (1 imported)").fetchSemanticsNodes().isNotEmpty()}
        ui.onNodeWithTag("ai_connect_gallery").performScrollTo().performClick();ui.onNodeWithTag("ai_select_all").performScrollTo().performClick();ui.onNodeWithTag("ai_apply_photos").performScrollTo().performClick()
        ui.onNodeWithText("Product photos (1/6)").assertExists()
        ui.onNodeWithTag("ai_connect_photos").performScrollTo().performClick();ui.onNodeWithTag("ai_photo_open").performScrollTo().assertIsNotEnabled();ui.onNodeWithTag("ai_external_consent").performScrollTo().performClick();ui.onNodeWithTag("ai_photo_copy").performScrollTo().performClick();ui.onNodeWithTag("ai_close").performClick()
        ui.onNodeWithText("Next",substring=false).performScrollTo().performClick();step(3);ui.onNodeWithText("Next",substring=false).performScrollTo().performClick();step(4)
        ui.onNodeWithTag("ai_connect_content").performScrollTo().performClick();waitFor("ai_content_raw")
        ui.onNodeWithTag("ai_content_raw").performScrollTo().performTextReplacement("""{"campaigns":[{"platform":"WHATSAPP","headline":"New shirt","caption":"Visit our shop","cta":"Message us","hashtags":["#Shirt"],"description":"Blue shirt","videoScript":"Show the product"}]}""")
        hideKeyboard();ui.onNodeWithTag("ai_parse").performScrollTo().performClick();waitFor("ai_edit_headline")
        ui.onNodeWithTag("ai_apply_content").performScrollTo().assertIsNotEnabled();ui.onNodeWithTag("ai_verify_content").performScrollTo().performClick();ui.onNodeWithTag("ai_apply_content").performScrollTo().performClick();step(5)
        ui.onNodeWithText("New shirt",substring=false).assertExists();ui.onNodeWithText("Show the product",substring=false).assertExists()
        ui.activityRule.scenario.recreate();step(5);ui.onNodeWithText("New shirt",substring=false).assertExists()
        ui.onNodeWithTag("save_post_button").performScrollTo().performClick()
        ui.waitUntil(15000) { ui.onAllNodesWithText("Campaign saved. Photos and extra AI content stay on this device.").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithTag("nav_saved").performClick()
        waitFor("saved_ai_details")
        ui.onNodeWithTag("saved_ai_details").performClick()
        ui.onNodeWithText("Saved AI content").assertExists()
        ui.onNodeWithText("Show the product",substring=false).assertExists()
        ui.onNodeWithText("Close",substring=false).performClick()
        ui.activityRule.scenario.recreate()
        waitFor("saved_ai_details")
        ui.onNodeWithTag("saved_ai_details").performClick()
        ui.onNodeWithText("Blue shirt",substring=false).assertExists()
        ui.onNodeWithText("Close",substring=false).performClick()
    }
}
