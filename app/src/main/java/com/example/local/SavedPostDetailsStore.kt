package com.example.local

import com.example.model.GeneratedCampaignDraft
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Extra AI content stays on this device, alongside the account's saved post photos.
 *  The existing Firestore post schema remains compatible with deployed older rules. */
@Serializable
data class SavedPostDetails(
    val description: String = "",
    val seoKeywords: List<String> = emptyList(),
    val posterCopy: String = "",
    val videoScript: String = "",
    val externalSource: String = ""
) {
    fun sections(): List<Pair<String, String>> = listOf(
        "Description" to description,
        "SEO keywords" to seoKeywords.joinToString(", "),
        "Poster copy" to posterCopy,
        "Reel / Shorts script" to videoScript
    ).filter { it.second.isNotBlank() }

    fun applyTo(draft: GeneratedCampaignDraft): GeneratedCampaignDraft = draft.copy(
        description = description,
        seoKeywords = seoKeywords,
        posterCopy = posterCopy,
        videoScript = videoScript,
        externalSource = externalSource
    )

    companion object {
        fun from(draft: GeneratedCampaignDraft) = SavedPostDetails(
            draft.description.take(2000),
            draft.seoKeywords.take(15).map { it.take(80) },
            draft.posterCopy.take(300),
            draft.videoScript.take(3000),
            draft.externalSource.take(50)
        )
    }
}

/** Separate atomic files avoid rewriting every saved post when one changes. */
class SavedPostDetailsStore(private val directory: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun file(postId: String): File {
        require(postId.matches(Regex("[A-Za-z0-9_-]{1,128}"))) { "Invalid saved post ID." }
        return File(directory, "$postId.json")
    }

    fun read(postId: String): SavedPostDetails? = runCatching {
        val source = file(postId)
        if (!source.isFile || source.length() > 64_000) null
        else json.decodeFromString<SavedPostDetails>(source.readText())
    }.getOrNull()

    fun save(postId: String, content: SavedPostDetails) {
        val destination = file(postId)
        if (content.sections().isEmpty() && content.externalSource.isBlank()) {
            delete(postId)
            return
        }
        check(directory.isDirectory || directory.mkdirs()) { "Could not create saved content directory." }
        val temp = File.createTempFile("post_", ".tmp", directory)
        try {
            temp.writeText(json.encodeToString(SavedPostDetails.serializer(), content))
            Files.move(temp.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            temp.delete()
        }
    }

    fun delete(postId: String) {
        val source = file(postId)
        check(!source.exists() || source.delete()) { "Could not remove saved AI content." }
    }
}
