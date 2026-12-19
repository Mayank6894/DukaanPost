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
}
