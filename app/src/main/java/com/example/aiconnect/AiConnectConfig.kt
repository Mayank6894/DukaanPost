package com.example.aiconnect

import com.example.BuildConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import kotlinx.coroutines.tasks.await

/** Bundled defaults work without Firebase or network on Preview; remote values are public templates, never secrets. */
data class AiConnectConfig(val enabled:Boolean=true, val photoPrompt:String=AiConnect.PHOTO_PROMPT, val contentPrompt:String=AiConnect.CONTENT_PROMPT, val briefPrompt:String=AiConnect.BRIEF_PROMPT, val version:String=AI_CONNECT_PROMPT_VERSION) {
    companion object {
        suspend fun fetch(): AiConnectConfig {
            if (BuildConfig.OFFLINE_PREVIEW) return AiConnectConfig()
            val rc=FirebaseRemoteConfig.getInstance()
            rc.setDefaultsAsync(mapOf("ai_connect_enabled" to true, "ai_connect_photo_prompt" to AiConnect.PHOTO_PROMPT,"ai_connect_content_prompt" to AiConnect.CONTENT_PROMPT,"ai_connect_brief_prompt" to AiConnect.BRIEF_PROMPT,"ai_connect_prompt_version" to AI_CONNECT_PROMPT_VERSION)).await()
            rc.activate().await()
            val active=AiConnectConfig(rc.getBoolean("ai_connect_enabled"), rc.getString("ai_connect_photo_prompt").take(6000).ifBlank { AiConnect.PHOTO_PROMPT },rc.getString("ai_connect_content_prompt").take(6000).ifBlank { AiConnect.CONTENT_PROMPT }, rc.getString("ai_connect_brief_prompt").take(6000).ifBlank { AiConnect.BRIEF_PROMPT },rc.getString("ai_connect_prompt_version").take(50).ifBlank { AI_CONNECT_PROMPT_VERSION })
            // The new template is used next startup, so it cannot interrupt an active draft.
            rc.fetch()
            return active
        }
    }
}
