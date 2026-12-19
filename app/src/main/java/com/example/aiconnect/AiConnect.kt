package com.example.aiconnect

import com.example.local.LocalCampaign
import com.example.model.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

const val MAX_AI_IMPORT = 20000
const val MAX_AI_GALLERY = 36
const val AI_CONNECT_PROMPT_VERSION = "1"

/** Local, deterministic prompts; no API credentials or network requests. */
object AiConnect {
    const val PHOTO_PROMPT = "Act as an expert commercial product photographer. Examine the attached original product photo(s). Identify the actual category, colors, pattern, design, proportions, fabric/material, branding and packaging. Create realistic commercial photographs while preserving the actual product's visible identity. Change only the setting, lighting, composition and presentation. Do not invent features, unseen views, labels, prices, offers or endorsements. If using a model would misrepresent the product, use a studio scene instead. Return separate images, not a collage. If your interface supports only one image per request, create the first requested style and wait for the next request."
    const val CONTENT_PROMPT = "Act as a marketing copywriter for an Indian shop. Use only the product facts provided; do not invent discounts, prices, stock, guarantees, urgency, testimonials, contact details or performance claims. Match the selected language, tone and platform. Return valid JSON only. Keep headlines under 100 characters, captions under 2000, CTA under 140, at most 10 relevant hashtags, and optional description, SEO keywords, poster copy and video script. Leave an unknown field blank."
    const val BRIEF_PROMPT = "Organize these dictated or typed product details into a clear short product brief. Preserve every confirmed fact, price and offer exactly. Do not add facts or contact details. Return only the improved text, no commentary."
    val styles = listOf("Classic white studio", "Luxury studio", "Lifestyle scene", "Premium catalog", "Festive creative", "Creative showcase")
    private val json = Json { ignoreUnknownKeys = true; isLenient = false }

    fun platforms(c: LocalCampaign) = MarketingPlatform.entries.filter { c.platforms and (1 shl it.ordinal) != 0 }
    private fun facts(c: LocalCampaign): String = "Product details: ${c.brief.take(1500)}\nConfirmed offer (use exactly; blank means no offer): ${c.offer.take(30)}\nLanguage: ${c.language.label}\nTone: ${c.tone.label}\nGoal: ${c.type.label}"
    fun photo(c: LocalCampaign, selectedStyle: Int? = null, modelShot: Boolean = false, template: String = PHOTO_PROMPT): String {
        val requested = if (selectedStyle == null) styles else listOf(styles[selectedStyle.coerceIn(styles.indices)])
        val styleText = if (modelShot) requested.map { if (it == "Creative showcase") "Model photoshoot if suitable and accurately representing the product; otherwise creative showcase" else it } else requested
        return "${template.trim()}\n\n${facts(c)}\nAdapt the scenery to the actual product category: clothing — fabric detail and authentic mannequin/model if requested; jewelry — macro detail and premium display; food — fresh tabletop and natural light; electronics — clean technical studio and accurate device proportions; cosmetics — ingredient-neutral studio and packaging detail; furniture/home goods — plausible room scene. For other products choose a suitable commercial setup. ${styleText.size} separate image(s): ${styleText.joinToString("; ")}. Preserve the product and do not add poster text."
    }
    fun content(c: LocalCampaign, field: ContentField? = null, target: MarketingPlatform? = null, template: String = CONTENT_PROMPT): String {
        val selected = if (target != null && target in platforms(c)) listOf(target) else platforms(c)
        val format = if (field == null) "{\"campaigns\":[{\"platform\":\"${selected.firstOrNull()?.name ?: "WHATSAPP"}\",\"headline\":\"\",\"caption\":\"\",\"description\":\"\",\"cta\":\"\",\"hashtags\":[],\"seoKeywords\":[],\"posterCopy\":\"\",\"videoScript\":\"\"}]}" else "{\"campaigns\":[{\"platform\":\"${selected.firstOrNull()?.name ?: "WHATSAPP"}\",\"${field.key}\":${if (field.isList) "[]" else "\"\""}}]}"
        return "${template.trim()}\n\n${facts(c)}\nSelected platforms (exact IDs): ${selected.joinToString { it.name }}. ${if (field != null) "Generate only ${field.label} for the selected platform." else "Generate a separate item for every selected platform; use a concise WhatsApp message, Instagram caption/reel script, YouTube Shorts title/description/script where appropriate."}\nUse this output schema: $format"
    }
    fun brief(c: LocalCampaign, template: String = BRIEF_PROMPT) = "${template.trim()}\n\n${facts(c)}"
    /** Bound input and unwrap fenced or surrounding prose; never follow links or arbitrary instructions. */
    fun parse(raw: String, c: LocalCampaign, field: ContentField? = null, target: MarketingPlatform? = null): ParsedContent {
        require(raw.isNotBlank() && raw.length <= MAX_AI_IMPORT) { "Paste a response of 1–20,000 characters." }
        val selected = platforms(c)
        require(selected.isNotEmpty()) { "Select at least one platform." }
        val start = raw.indexOf('{'); val end = raw.lastIndexOf('}')
        require(start >= 0 && end > start) { "No structured response found. Use manual editing below or copy the prompt again." }
        val obj = json.parseToJsonElement(raw.substring(start, end + 1)).jsonObject
        val rows = obj["campaigns"]?.jsonArray ?: error("Response must contain a campaigns list.")
        require(rows.size in 1..MarketingPlatform.entries.size) { "Invalid campaign count." }
        val seen = mutableSetOf<MarketingPlatform>()
        val values = rows.map { item ->
            val o = item.jsonObject
            val key = o.text("platform", 50)
            val p = MarketingPlatform.entries.firstOrNull { it.name.equals(key, true) } ?: error("Unknown platform: $key")
            require(p in selected && (target == null || p == target)) { "Response includes a platform outside this request: ${p.label}." }
            require(seen.add(p)) { "Duplicate platform: ${p.label}." }
            val old = c.results.firstOrNull { it.platform == p } ?: blank(c, p)
            // An absent, null or wrong-type field must not silently erase existing content.
            // An explicit empty string/list is allowed for optional fields and reviewed by the merchant.
            if (field != null) {
                require(target != null && p == target) { "Select one platform for field regeneration." }
                require(o.hasValidField(field)) { "Missing or invalid ${field.label}. Copy a new response or use manual review." }
            }
            val parsed = old.copy(
                title = if (o.hasValidField(ContentField.HEADLINE)) o.text("headline", 100).ifBlank { o.text("title", 100) } else old.title,
                caption = if (o.hasValidField(ContentField.CAPTION)) o.text("caption", 2000) else old.caption,
                description = if (o.hasValidField(ContentField.DESCRIPTION)) o.text("description", 2000) else old.description,
                callToAction = if (o.hasValidField(ContentField.CTA)) o.text("cta", 140).ifBlank { o.text("callToAction", 140) } else old.callToAction,
                hashtags = if (o.hasValidField(ContentField.HASHTAGS)) o.words("hashtags", 10, 50, true) else old.hashtags,
                seoKeywords = if (o.hasValidField(ContentField.SEO)) o.words("seoKeywords", 15, 80, false) else old.seoKeywords,
                posterCopy = if (o.hasValidField(ContentField.POSTER)) o.text("posterCopy", 300) else old.posterCopy,
                videoScript = if (o.hasValidField(ContentField.SCRIPT)) o.text("videoScript", 3000) else old.videoScript,
                marketingTip = "Imported from your AI response. Verify all product facts before sharing.",
                offerBadge = c.offer.take(30),
                externalSource = "AI Connect"
            )
            if(field == null) parsed else field.merge(old,parsed).copy(externalSource="AI Connect", offerBadge=c.offer.take(30))
        }
        return ParsedContent(values, (if(target == null) selected else listOf(target)).filterNot { it in seen })
    }
    private fun JsonObject.hasValidField(field: ContentField): Boolean {
        val keys = when (field) {
            ContentField.HEADLINE -> listOf("headline", "title")
            ContentField.CTA -> listOf("cta", "callToAction")
            else -> listOf(field.key)
        }
        return keys.any { key ->
            when (val value = this[key]) {
                is JsonArray -> field.isList && value.all { it is JsonPrimitive && it.isString }
                is JsonPrimitive -> value.isString
                else -> false
            }
        }
    }
    private fun JsonObject.text(key: String, max: Int): String = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty().trim().take(max)
    private fun JsonObject.words(key: String, max: Int, size: Int, tags: Boolean): List<String> {
        val raw = when(val value = this[key]) { is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }; is JsonPrimitive -> if (value.isString) value.content.split(if(tags) Regex("[,\\s]+") else Regex("[,\\n]+")) else emptyList(); else -> emptyList() }
        return raw.map { it.trim() }.filter { it.isNotBlank() }.map { if(tags) "#"+it.trimStart('#').replace(Regex("[^\\p{L}\\p{M}\\p{N}_]"), "") else it }.filter { it!="#" }.map { it.take(size) }.distinct().take(max)
    }
    fun blank(c: LocalCampaign, p: MarketingPlatform) = GeneratedCampaignDraft("",c.offer.take(30),"","",emptyList(),"Imported from your AI response. Verify all product facts before sharing.",p,c.type,c.language,externalSource="AI Connect")
    fun valid(d: GeneratedCampaignDraft) = d.title.isNotBlank() && d.caption.isNotBlank() && d.title.length<=100 && d.caption.length<=2000 && d.callToAction.length<=140 && d.hashtags.size<=10 && d.hashtags.all { it.length in 2..50 }
    fun normalizedTags(text:String) = JsonObject(mapOf("hashtags" to JsonPrimitive(text))).words("hashtags",10,50,true)
}

enum class ContentField(val label: String, val key: String, val isList:Boolean=false) {
    HEADLINE("Headline","headline"), CAPTION("Caption","caption"), DESCRIPTION("Description","description"), CTA("Call to action","cta"), HASHTAGS("Hashtags","hashtags",true), SEO("SEO keywords","seoKeywords",true), POSTER("Poster copy","posterCopy"), SCRIPT("Reel / Shorts script","videoScript");
    fun merge(old: GeneratedCampaignDraft, new: GeneratedCampaignDraft) = when(this) {
        HEADLINE -> old.copy(title=new.title); CAPTION -> old.copy(caption=new.caption); DESCRIPTION -> old.copy(description=new.description); CTA -> old.copy(callToAction=new.callToAction); HASHTAGS -> old.copy(hashtags=new.hashtags); SEO -> old.copy(seoKeywords=new.seoKeywords); POSTER -> old.copy(posterCopy=new.posterCopy); SCRIPT -> old.copy(videoScript=new.videoScript)
    }
}
data class ParsedContent(val drafts: List<GeneratedCampaignDraft>, val missing: List<MarketingPlatform>)
@Serializable data class AiImportRecord(val raw:String, val timestamp:Long=System.currentTimeMillis(), val kind:String="content")
@Serializable data class AiGalleryPhoto(val path:String, val hash:String, val label:String="Imported AI photo")
@Serializable data class AiHandoffState(val kind:String, val prompt:String, val field:String="", val target:String="", val sourceBrief:String="", val sourceOffer:String="", val sourceMask:Int=0, val sourceLanguage:String="", val sourceTone:String="", val sourceType:String="") {
    fun matches(c: LocalCampaign) = sourceBrief==c.brief && sourceOffer==c.offer && sourceMask==c.platforms && sourceLanguage==c.language.name && sourceTone==c.tone.name && sourceType==c.type.name
}
