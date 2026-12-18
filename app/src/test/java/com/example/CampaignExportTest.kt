package com.example

import com.example.model.MarketingPlatform
import com.example.util.PosterFormat
import com.example.util.PosterShareHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignExportTest {
    @Test fun exportIncludesAttributionEvenWithShopContact() {
        val text = PosterShareHelper.formatShareableCopy(
            "नई शर्ट", "₹499 में उपलब्ध", "आज ऑर्डर करें", listOf("#Shirts"), "Test Shop", "1234567890"
        )
        assertTrue(text.endsWith("Made with DukaanPost"))
        assertTrue(text.contains("₹499"))
        assertTrue(text.contains("Test Shop • 1234567890"))
    }

    @Test fun emptyOptionalFieldsDoNotSuppressBrand() {
        assertEquals("Made with DukaanPost",
            PosterShareHelper.formatShareableCopy("", "", "", emptyList(), "", ""))
    }

    @Test fun posterFormatsMatchSocialRatios() {
        assertEquals(PosterFormat.SQUARE.width, PosterFormat.SQUARE.height)
        assertEquals(PosterFormat.PORTRAIT.width * 5, PosterFormat.PORTRAIT.height * 4)
        assertEquals(PosterFormat.STORY.width * 16, PosterFormat.STORY.height * 9)
    }

    @Test fun platformParsingSupportsShortsAndLegacyFallback() {
        assertEquals(MarketingPlatform.YOUTUBE, MarketingPlatform.fromRaw("YOUTUBE"))
        assertEquals(MarketingPlatform.WHATSAPP, MarketingPlatform.fromRaw(null))
        assertEquals(MarketingPlatform.WHATSAPP, MarketingPlatform.fromRaw("unknown"))
    }
}
