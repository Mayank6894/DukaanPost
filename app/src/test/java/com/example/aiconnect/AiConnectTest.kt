package com.example.aiconnect
import com.example.local.*
import com.example.model.*
import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.json.Json

class AiConnectTest {
    private val c=LocalCampaign(brief="Blue shirt",offer="₹499",platforms=(1 shl MarketingPlatform.WHATSAPP.ordinal) or (1 shl MarketingPlatform.INSTAGRAM.ordinal))
    private val sample="""{"campaigns":[{"platform":"WHATSAPP","headline":"New shirts","caption":"Visit our shop","description":"Blue shirt","cta":"Message us","hashtags":["shirt","#shirt","#New"],"seoKeywords":["blue shirt"],"posterCopy":"New stock","videoScript":"Show shirt"},{"platform":"INSTAGRAM","headline":"New style","caption":"Explore the collection"}]}"""
    @Test fun sixStylesAndPreservation() {val prompt=AiConnect.photo(c);AiConnect.styles.forEach {assertTrue(prompt.contains(it))};assertTrue(prompt.contains("separate images"));assertTrue(prompt.contains("₹499"));assertFalse(prompt.contains("Model photoshoot"));assertTrue(AiConnect.photo(c,5,true).contains("Model photoshoot"))}
    @Test fun selectedPlatformsAndFields() { val prompt=AiConnect.content(c);assertTrue(prompt.contains("WHATSAPP, INSTAGRAM"));assertTrue(prompt.contains("videoScript"));assertFalse(prompt.contains("YOUTUBE,"));assertTrue(AiConnect.content(c,ContentField.CTA,MarketingPlatform.INSTAGRAM).contains("Generate only Call to action")) }
    @Test fun parseFencedAllFieldsAndLockOffer() {val out=AiConnect.parse("```json\n$sample\n```",c);assertEquals(2,out.drafts.size);assertTrue(out.missing.isEmpty());val d=out.drafts.first();assertEquals("₹499",d.offerBadge);assertEquals("Blue shirt",d.description);assertEquals(listOf("#shirt","#New"),d.hashtags);assertEquals("Show shirt",d.videoScript);assertTrue(AiConnect.valid(d))}
    @Test fun partialPlatformsReported() {val out=AiConnect.parse("""{"campaigns":[{"platform":"WHATSAPP","headline":"A","caption":"B"}]}""",c);assertEquals(listOf(MarketingPlatform.INSTAGRAM),out.missing)}
    @Test fun malformedDuplicateAndForeignRejected() {listOf("not json", """{"campaigns":[{"platform":"YOUTUBE"}]}""", """{"campaigns":[{"platform":"WHATSAPP"},{"platform":"WHATSAPP"}]}""").forEach {assertTrue(runCatching {AiConnect.parse(it,c)}.isFailure)} }
    @Test fun oneFieldKeepsOtherFields() {val old=AiConnect.parse(sample,c).drafts.first();val current=c.copy(results=listOf(old));val out=AiConnect.parse("""{"campaigns":[{"platform":"WHATSAPP","cta":"Call now"}]}""",current,ContentField.CTA,MarketingPlatform.WHATSAPP).drafts.single();assertEquals(old.title,out.title);assertEquals(old.caption,out.caption);assertEquals("Call now",out.callToAction);assertEquals(old.videoScript,out.videoScript)}
    @Test fun invalidBlankAndOversize() {assertFalse(AiConnect.valid(AiConnect.blank(c,MarketingPlatform.WHATSAPP)));assertTrue(runCatching {AiConnect.parse("x".repeat(MAX_AI_IMPORT+1),c)}.isFailure)}
    @Test fun galleryPreservesOriginalAndUnused() {val local=c.copy(photos=listOf(LocalPhoto("original")),aiGallery=(1..6).map {AiGalleryPhoto("ai$it","hash$it")},results=AiConnect.parse(sample,c).drafts);val picked=local.selectAiPhotos((1..6).map {"ai$it"});assertEquals(6,picked.photos.size);assertEquals("original",picked.archivedOriginals.single().original);assertEquals(6,picked.aiGallery.size);assertTrue(picked.results.isEmpty());assertTrue(runCatching {local.selectAiPhotos(listOf("missing"))}.isFailure);assertTrue(runCatching {local.selectAiPhotos(listOf("ai1","ai1"))}.isFailure)}
    @Test fun draftOldJsonDefaultsAndNewFieldsRoundTrip() {val json=Json{ignoreUnknownKeys=true;encodeDefaults=true};val old=json.decodeFromString<LocalCampaign>("""{"brief":"old"}""");assertTrue(old.aiGallery.isEmpty());val new=c.copy(aiHistory=listOf(AiImportRecord(sample)),aiGallery=listOf(AiGalleryPhoto("file","hash")),results=AiConnect.parse(sample,c).drafts);assertEquals(new,json.decodeFromString<LocalCampaign>(json.encodeToString(LocalCampaign.serializer(),new)))}
    @Test fun staleHandoffDetectsChangedOfferAndLanguage() {val handoff=AiHandoffState("content","prompt",sourceBrief=c.brief,sourceOffer=c.offer,sourceMask=c.platforms,sourceLanguage=c.language.name,sourceTone=c.tone.name,sourceType=c.type.name);assertTrue(handoff.matches(c));assertFalse(handoff.matches(c.copy(offer="₹999")));assertFalse(handoff.matches(c.copy(language=PostLanguage.HINDI)))}
    @Test fun omittedOrMalformedRegenerationNeverErasesExistingCopy() {
        val old = AiConnect.parse(sample,c).drafts.first()
        val current = c.copy(results=listOf(old))
        for (fragment in listOf("", ",\"cta\":null", ",\"cta\":17", ",\"cta\":[]")) {
            val raw = """{"campaigns":[{"platform":"WHATSAPP"$fragment}]}"""
            assertTrue(runCatching { AiConnect.parse(raw,current,ContentField.CTA,MarketingPlatform.WHATSAPP) }.isFailure)
        }
        val response = """{"campaigns":[{"platform":"WHATSAPP","headline":"New headline","caption":"New caption","hashtags":null}]}"""
        val parsed = AiConnect.parse(response,current).drafts.single()
        assertEquals(old.hashtags,parsed.hashtags)
        assertEquals(old.description,parsed.description)
        assertEquals("New headline",parsed.title)
    }
    @Test fun malformedNullListsDoNotBecomeHashtags() {
        val raw = """{"campaigns":[{"platform":"WHATSAPP","headline":"A","caption":"B","hashtags":null,"seoKeywords":42}]}"""
        val draft = AiConnect.parse(raw,c).drafts.single()
        assertTrue(draft.hashtags.isEmpty())
        assertTrue(draft.seoKeywords.isEmpty())
    }
}
