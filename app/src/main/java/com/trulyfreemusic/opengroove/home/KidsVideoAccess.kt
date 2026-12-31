package com.trulyfreemusic.opengroove.home

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI

internal fun kidsVideoOrigin(server: String): String? {
    val uri = URI(server)
    // The video gateway is on the same origin as Navidrome, even when
    // Navidrome has a base path. HTTP loopback supports the local fixture.
    if (uri.scheme != "https" && !(uri.scheme == "http" && uri.host == "127.0.0.1")) return null
    return "${uri.scheme}://${uri.rawAuthority}"
}

internal fun kidsVideoProof(config: HomeMusicConfig, salt: String): String =
    listOf(
        "u" to config.username,
        "t" to digest("MD5", config.password + salt),
        "s" to salt,
    ).joinToString("&") { (key, value) -> "$key=${encodeHome(value)}" }

// These credentials only live in memory. Neither type is a data class, so
// the default toString does not include token values.
internal class KidsVideoAccess private constructor(
    val ids: Set<String>,
    private val origin: String,
    private val token: String,
    private val noLyricsIds: Set<String>,
) {
    fun source(id: String): KidsVideoSource {
        if (id !in ids) throw HomeMusicException("This video is unavailable.")
        return KidsVideoSource("$origin/og-api/video?id=${encodeHome(id)}", token, id in noLyricsIds)
    }

    companion object {
        val EMPTY = KidsVideoAccess(emptySet(), "", "", emptySet())
        private val tokenPattern = Regex("[0-9a-f]{64}")

        fun fromJson(origin: String, json: JSONObject): KidsVideoAccess {
            val ids = json.optJSONArray("ids").videoIds()
            if (ids.isEmpty()) return EMPTY
            val token = json.optString("token")
            if (!tokenPattern.matches(token)) throw HomeMusicException("This video is unavailable.")
            return KidsVideoAccess(ids, origin, token, json.optJSONArray("noLyricsIds").videoIds())
        }

        private fun JSONArray?.videoIds(): Set<String> {
            if (this == null) return emptySet()
            return buildSet {
                for (index in 0 until length()) {
                    val id = opt(index) as? String
                    if (!id.isNullOrBlank()) add(id)
                }
            }
        }
    }
}

internal class KidsVideoSource(
    private val url: String,
    private val token: String,
    val hasNoLyricsVersion: Boolean,
) {
    val requestHeaders: Map<String, String> get() = mapOf("X-OpenGroove-Video" to token)

    fun url(lyrics: Boolean): String = if (!lyrics && hasNoLyricsVersion) "$url&lyrics=off" else url
}
