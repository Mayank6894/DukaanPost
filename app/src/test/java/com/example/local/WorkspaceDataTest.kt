package com.example.local

import com.example.model.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class WorkspaceDataTest {
    private val json=Json{ignoreUnknownKeys=true;encodeDefaults=true}
    @Test fun incompleteCampaignAndImagesRoundTrip() {
        val c=LocalCampaign(brief="Cotton shirt",offer="₹499",photos=listOf(LocalPhoto("original.jpg","edit.png")),platforms=3)
        val data=WorkspaceData(activeId=c.id,campaigns=listOf(c))
        val restored=json.decodeFromString<WorkspaceData>(json.encodeToString(WorkspaceData.serializer(),data))
        assertEquals(c,restored.current)
        assertTrue(restored.current!!.hasContent)
        assertEquals("edit.png",restored.current!!.photos.first().current)
    }
    @Test fun generatedDraftAndShareStateRoundTrip() {
        val result=GeneratedCampaignDraft("New arrival","₹499","Confirmed shirt offer","Visit",emptyList(),"",MarketingPlatform.WHATSAPP,CampaignType.NEW_ARRIVAL,PostLanguage.HINGLISH)
        val c=LocalCampaign(results=listOf(result),shared=listOf("WHATSAPP"))
        val restored=json.decodeFromString<LocalCampaign>(json.encodeToString(LocalCampaign.serializer(),c))
        assertEquals(result,restored.results.single())
        assertEquals(listOf("WHATSAPP"),restored.shared)
        assertTrue(restored.confirmed.isEmpty())
    }
    @Test fun oldOrEmptyWorkspaceCanBeRead() {
        val blank=json.decodeFromString<WorkspaceData>("{}")
        assertNull(blank.current)
        assertFalse(LocalCampaign().hasContent)
    }
    @Test fun newAndResumePreserveIndependentDraftAndStep() {
        val initial=WorkspaceData().newDraft()
        val first=initial.current!!.copy(brief="Shirt",wizardStep=3)
        val stored=initial.copy(campaigns=listOf(first))
        val newer=stored.newDraft()
        assertNotEquals(first.id,newer.activeId)
        assertEquals(1,newer.current!!.resumeStep)
        assertTrue(newer.current!!.brief.isEmpty())
        val resumed=newer.openDraft(first.id)
        val reloaded=json.decodeFromString<WorkspaceData>(json.encodeToString(WorkspaceData.serializer(),resumed))
        assertEquals("Shirt",reloaded.current!!.brief)
        assertEquals(3,reloaded.current!!.resumeStep)
        assertEquals(2,reloaded.campaigns.size)
    }
    @Test fun emptyScratchDraftIsNotDuplicated() {
        val first=WorkspaceData().newDraft()
        val second=first.newDraft()
        assertNotEquals(first.activeId,second.activeId)
        assertEquals(1,second.campaigns.size)
    }
    @Test fun invalidReviewStepIsClamped() {
        val c=LocalCampaign(wizardStep=5)
        assertEquals(4,c.resumeStep)
        assertEquals(1,LocalCampaign(wizardStep=-4).resumeStep)
    }
    @Test(expected=IllegalArgumentException::class)
    fun missingDraftIsRejected() { WorkspaceData().newDraft().openDraft("missing") }
    @Test fun allSixDesignsRetainOriginalAndInvalidateOldResults() {
        val photo=LocalPhoto("original.jpg", variants=(1..6).map{LocalVariant("Design $it","variant$it.jpg")})
        val result=GeneratedCampaignDraft("New arrival","₹499","Confirmed shirt offer","Visit",emptyList(),"",MarketingPlatform.WHATSAPP,CampaignType.NEW_ARRIVAL,PostLanguage.HINGLISH)
        val c=LocalCampaign(photos=listOf(photo),results=listOf(result),shared=listOf("WHATSAPP"),confirmed=listOf("WHATSAPP"),wizardStep=5,selectedPlatform="WHATSAPP")
        val next=c.withAllDesigns(0)
        assertEquals(6,next.photos.size)
        assertTrue(next.photos.all{it.original=="original.jpg"})
        assertEquals(6,next.photos.map{it.current}.distinct().size)
        assertTrue(next.results.isEmpty())
        assertTrue(next.confirmed.isEmpty())
        assertEquals(4,next.resumeStep)
        assertEquals("",next.selectedPlatform)
    }
    @Test fun allDesignsCannotSilentlyDiscardOtherProducts() {
        val photo=LocalPhoto("original.jpg",variants=(1..6).map{LocalVariant("Design $it","variant$it.jpg")})
        val c=LocalCampaign(photos=listOf(photo,LocalPhoto("other.jpg")))
        assertTrue(runCatching{c.withAllDesigns(0)}.isFailure)
        assertEquals(2,c.photos.size)
    }
    @Test fun selectedPlatformSurvivesRoundTrip() {
        val a=GeneratedCampaignDraft("New arrival","₹499","Confirmed shirt offer","Visit",emptyList(),"",MarketingPlatform.WHATSAPP,CampaignType.NEW_ARRIVAL,PostLanguage.HINGLISH)
        val b=a.copy(platform=MarketingPlatform.INSTAGRAM)
        val c=LocalCampaign(results=listOf(a,b),selectedPlatform=b.platform.name,wizardStep=5)
        val restored=json.decodeFromString<LocalCampaign>(json.encodeToString(LocalCampaign.serializer(),c))
        assertEquals(b,restored.selectedResult)
        assertEquals(5,restored.resumeStep)
    }
}
