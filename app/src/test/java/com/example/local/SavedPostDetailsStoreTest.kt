package com.example.local

import com.example.model.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SavedPostDetailsStoreTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun extendedFieldsSurviveNewStoreAndApplyWithoutChangingCoreDraft() {
        val dir = temp.newFolder()
        val draft = GeneratedCampaignDraft(
            title = "New shirts", offerBadge = "499", caption = "Visit today",
            callToAction = "Call us", hashtags = listOf("#Shirts"), marketingTip = "",
            platform = MarketingPlatform.INSTAGRAM, campaignType = CampaignType.PRODUCT_SPOTLIGHT,
            language = PostLanguage.HINDI, description = "Cotton shirt",
            seoKeywords = listOf("cotton"), posterCopy = "Fresh stock",
            videoScript = "Show the product", externalSource = "AI Connect"
        )
        val content = SavedPostDetails.from(draft)
        SavedPostDetailsStore(dir).save("post_1", content)
        val reopened = SavedPostDetailsStore(dir).read("post_1")!!
        assertEquals(content, reopened)
        assertEquals(draft, reopened.applyTo(draft.copy(description="", seoKeywords=emptyList(), posterCopy="", videoScript="", externalSource="")))
    }

    @Test fun legacyMissingDeletionAndInvalidIdsAreSafe() {
        val store = SavedPostDetailsStore(temp.newFolder())
        assertNull(store.read("old-post"))
        store.save("post-1", SavedPostDetails(description="Product"))
        store.save("post-1", SavedPostDetails(description="Edited"))
        assertEquals("Edited",store.read("post-1")?.description)
        store.delete("post-1")
        assertNull(store.read("post-1"))
        assertNull(store.read("../secret"))
        assertTrue(runCatching { store.save("../secret", SavedPostDetails(description="Unsafe")) }.isFailure)
    }
}
