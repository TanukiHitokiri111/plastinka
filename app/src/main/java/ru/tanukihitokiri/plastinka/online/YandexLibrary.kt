package ru.tanukihitokiri.plastinka.online

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class YandexPlaylist(val kind: Int, val ownerUid: Long, val title: String, val trackCount: Int, val own: Boolean)

object YandexLibrary {
    private const val BASE = "https://api.music.yandex.net"

    private fun get(path: String, token: String): JSONObject {
        if (token.isBlank()) error("Укажите токен Яндекс.Музыки в настройках")
        val connection = (URL(BASE + path).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10000
            readTimeout = 60000
            setRequestProperty("Authorization", "OAuth $token")
            setRequestProperty("User-Agent", "YandexMusicAndroid/24023621")
        }
        try {
            if (connection.responseCode !in 200..299) error("HTTP ${connection.responseCode}")
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun objects(array: JSONArray?): List<JSONObject> =
        if (array == null) emptyList() else (0 until array.length()).mapNotNull { array.optJSONObject(it) }

    fun account(token: String): Pair<Long, Boolean> {
        val result = get("/account/status", token).getJSONObject("result")
        return result.getJSONObject("account").getLong("uid") to (result.optJSONObject("plus")?.optBoolean("hasPlus") ?: false)
    }

    private fun playlist(json: JSONObject, own: Boolean) = YandexPlaylist(
        kind = json.getInt("kind"),
        ownerUid = json.getJSONObject("owner").getLong("uid"),
        title = json.optString("title"),
        trackCount = json.optInt("trackCount"),
        own = own
    )

    fun playlists(token: String): List<YandexPlaylist> {
        val uid = account(token).first
        val own = objects(get("/users/$uid/playlists/list", token).optJSONArray("result"))
            .map { playlist(it, true) }
        val liked = objects(get("/users/$uid/likes/playlists", token).optJSONArray("result"))
            .mapNotNull { it.optJSONObject("playlist") }.map { playlist(it, false) }
        return own + liked
    }

    private fun track(json: JSONObject) = OnlineTrack(
        id = json.getString("id"),
        title = json.optString("title"),
        artist = objects(json.optJSONArray("artists")).joinToString(", ") { it.optString("name") },
        album = objects(json.optJSONArray("albums")).firstOrNull()?.optString("title") ?: "",
        duration = if (json.isNull("durationMs")) null else json.optInt("durationMs") / 1000,
        quality = "mp3",
        source = "yandex",
        mark = json.optString("contentWarning").takeIf { it == "explicit" || it == "clean" }
    )

    fun playlistTracks(ownerUid: Long, kind: Int, token: String): List<OnlineTrack> {
        val result = get("/users/$ownerUid/playlists/$kind", token).getJSONObject("result")
        return objects(result.optJSONArray("tracks")).mapNotNull { it.optJSONObject("track") }.map { track(it) }
    }

    fun wave(token: String, batchId: String? = null): Pair<List<OnlineTrack>, String?> {
        val batch = batchId?.let { "&batch-id=${URLEncoder.encode(it, "UTF-8")}" } ?: ""
        val result = get("/rotor/station/user:onyourwave/tracks?settings2=true$batch", token).getJSONObject("result")
        val tracks = objects(result.optJSONArray("sequence"))
            .filter { it.optString("type") == "track" }
            .mapNotNull { it.optJSONObject("track") }.map { track(it) }
        return tracks to if (result.isNull("batchId")) null else result.optString("batchId")
    }
}
