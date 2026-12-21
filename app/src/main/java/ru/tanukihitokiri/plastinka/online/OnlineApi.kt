package ru.tanukihitokiri.plastinka.online

import android.content.ContentValues
import android.content.ContentUris
import kotlinx.coroutines.*
import kotlin.coroutines.resume
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Html
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import ru.tanukihitokiri.plastinka.data.AppSettings

data class OnlineSource(val id: String, val title: String, val full: Boolean)
data class SourceResult(val source: OnlineSource, val tracks: List<OnlineTrack>, val error: String?)
data class OnlineTrack(val id: String, val title: String, val artist: String, val album: String, val duration: Int?, val quality: String?, val source: String, val mark: String? = null, val url: String? = null)

object OnlineSources {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun path(s: String) = enc(s).replace("+", "%20")
    private fun connection(url: String, token: String = "", range: Boolean = false): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10000; readTimeout = 60000; instanceFollowRedirects = true
        setRequestProperty("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/131.0 Safari/537.36")
        if (token.isNotBlank()) setRequestProperty("Authorization", "OAuth $token")
        if (range) setRequestProperty("Range", "bytes=0-0")
    }
    private fun get(url: String, token: String = ""): String {
        val c = connection(url, token)
        try { if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}"); return c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }
    private fun objects(a: JSONArray?): List<JSONObject> = if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    fun list(settings: AppSettings): List<OnlineSource> = listOf(OnlineSource("yandex", "Yandex Music", settings.yandexToken.isNotBlank()), OnlineSource("muzofond", "Muzofond", true), OnlineSource("archive", "Internet Archive", true)) + if (settings.jamendoClientId.isNotBlank()) listOf(OnlineSource("jamendo", "Jamendo", true)) else emptyList()
    suspend fun searchAll(query: String, settings: AppSettings): List<SourceResult> = coroutineScope {
        list(settings).map { source -> async(Dispatchers.IO) {
            try {
                withTimeoutOrNull(12000) { SourceResult(source, search(source.id, query, settings), null) }
                    ?: SourceResult(source, emptyList(), "не ответил вовремя")
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { SourceResult(source, emptyList(), e.localizedMessage ?: "Ошибка") }
        } }.awaitAll()
    }
    suspend fun search(sourceId: String, query: String, settings: AppSettings): List<OnlineTrack> {
        if (sourceId == "archive") return archive(query)
        return suspendCancellableCoroutine { continuation ->
            Dispatchers.IO.dispatch(continuation.context, Runnable {
                try {
                    val tracks = when (sourceId) {
                        "yandex" -> yandex(query, settings.yandexToken)
                        "muzofond" -> muzofond(query)
                        "jamendo" -> jamendo(query, settings.jamendoClientId)
                        else -> error("Неизвестный источник")
                    }
                    continuation.resumeWith(Result.success(tracks))
                } catch (e: Exception) { continuation.resumeWith(Result.failure(e)) }
            })
        }
    }
    private fun yandex(q: String, token: String): List<OnlineTrack> {
        val root = JSONObject(get("https://api.music.yandex.net/search?text=${enc(q)}&type=track&page=0&pageSize=20", token))
        return objects(root.optJSONObject("result")?.optJSONObject("tracks")?.optJSONArray("results")).map { o ->
            OnlineTrack(o.getString("id"), o.optString("title"), objects(o.optJSONArray("artists")).joinToString(", ") { it.optString("name") }, objects(o.optJSONArray("albums")).firstOrNull()?.optString("title") ?: "", if(o.isNull("durationMs")) null else o.optInt("durationMs") / 1000, "mp3", "yandex", o.optString("contentWarning").takeIf { it == "explicit" || it == "clean" })
        }
    }
    private fun decode(s: String) = Html.fromHtml(s, Html.FROM_HTML_MODE_LEGACY).toString().trim()
    private fun attr(tag: String, name: String): String? = Regex("\\b${name}\\s*=\\s*[\"']([^\"']*)[\"']", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1)?.let { decode(it) }
    private fun muzofond(q: String): List<OnlineTrack> {
        val html = get("https://muzofond.fm/search/${enc(q)}")
        val item = Regex("<li\\b[^>]*class=[\"'][^\"']*\\bitem\\b[^\"']*[\"'][^>]*>", RegexOption.IGNORE_CASE)
        val matches = item.findAll(html).toList()
        return matches.mapIndexedNotNull { i, m ->
            val card = html.substring(m.range.first, if (i + 1 < matches.size) matches[i + 1].range.first else html.length)
            val play = Regex("<li\\b[^>]*class=[\"'][^\"']*\\bplay\\b[^\"']*[\"'][^>]*>", RegexOption.IGNORE_CASE).find(card)?.value ?: return@mapIndexedNotNull null
            val url = attr(play, "data-url") ?: return@mapIndexedNotNull null
            val host = try { URL(url).host } catch (_: Exception) { "" }
            if (!host.matches(Regex("dl[^.]*\\.muzofond\\.fm", RegexOption.IGNORE_CASE))) return@mapIndexedNotNull null
            fun span(name: String) = Regex("<span\\b[^>]*class=[\"'][^\"']*\\b$name\\b[^\"']*[\"'][^>]*>(.*?)</span>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(card)?.groupValues?.get(1)?.let { decode(it) } ?: ""
            OnlineTrack(url, span("track"), span("artist"), "", attr(m.value, "data-duration")?.toIntOrNull(), "mp3", "muzofond")
        }
    }
    private fun archiveUrl(identifier: String, filename: String) = "https://archive.org/download/${path(identifier)}/${path(filename)}"
    private fun available(url: String): Boolean { val c = connection(url, range = true).apply { connectTimeout = 3000; readTimeout = 3000 }; return try { c.responseCode == 200 || c.responseCode == 206 } catch (_: Exception) { false } finally { c.disconnect() } }
    private suspend fun <T> blockingIo(block: () -> T): T = suspendCancellableCoroutine { continuation ->
        Dispatchers.IO.dispatch(continuation.context, Runnable {
            try { continuation.resumeWith(Result.success(block())) }
            catch (e: Exception) { continuation.resumeWith(Result.failure(e)) }
        })
    }
    private suspend fun archive(q: String): List<OnlineTrack> = withTimeoutOrNull(12000) {
        val root = JSONObject(blockingIo { get("https://archive.org/advancedsearch.php?q=${enc(q + " AND mediatype:(audio)")}&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=year&rows=20&output=json") })
        coroutineScope {
            objects(root.optJSONObject("response")?.optJSONArray("docs")).take(5).map { doc -> async(Dispatchers.IO) {
                try {
                    withTimeoutOrNull(7000) {
                        val id = doc.getString("identifier")
                        val files = objects(JSONObject(blockingIo { get("https://archive.org/metadata/${path(id)}") }).optJSONArray("files")).filter { it.optString("format") == "MP3" || it.optString("name").endsWith(".mp3", true) }.sortedByDescending { it.optLong("size", 0) }
                        var file: JSONObject? = null
                        for (candidate in files) {
                            if (withTimeoutOrNull(3000) { blockingIo { available(archiveUrl(id, candidate.optString("name"))) } } == true) { file = candidate; break }
                        }
                        file?.let {
                            val creator = doc.opt("creator"); val artist = if (creator is JSONArray) (0 until creator.length()).joinToString(", ") { creator.optString(it) } else doc.optString("creator", "")
                            OnlineTrack("$id|${it.getString("name")}", doc.optString("title"), artist, "", null, "mp3", "archive")
                        }
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { null }
            } }.awaitAll().filterNotNull()
        }
    } ?: emptyList()
    private fun jamendo(q: String, clientId: String): List<OnlineTrack> {
        require(clientId.isNotBlank()) { "Укажите ключ Jamendo в настройках" }
        val root = JSONObject(get("https://api.jamendo.com/v3.0/tracks/?client_id=${enc(clientId)}&format=json&audioformat=mp32&audiodlformat=flac&imagesize=600&search=${enc(q)}&limit=10&type=single+albumtrack&order=relevance"))
        val headers = root.optJSONObject("headers")
        if (headers?.optString("status") != "success") error("Ошибка Jamendo: ${headers?.optString("error_message") ?: "неизвестная ошибка"}")
        return objects(root.optJSONArray("results")).map { o ->
            val download = o.optString("audiodownload")
            OnlineTrack(o.getString("id"), o.optString("name"), o.optString("artist_name"), o.optString("album_name"), if(o.isNull("duration")) null else o.optInt("duration"), "mp3", "jamendo", url = if(o.optBoolean("audiodownload_allowed") && download.isNotBlank()) download else o.optString("audio"))
        }
    }
    private fun yandexUrls(id: String, token: String): Pair<String, String> {
        val variants = objects(JSONObject(get("https://api.music.yandex.net/tracks/${path(id)}/download-info", token)).optJSONArray("result")).filter { it.optString("codec").equals("mp3", true) }
        val v = (variants.filter { !it.optBoolean("preview") }.ifEmpty { variants }).maxByOrNull { it.optInt("bitrateInKbps") } ?: error("MP3 не найден")
        val xml = get(v.getString("downloadInfoUrl"))
        fun tag(name: String) = Regex("<$name>(.*?)</$name>", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1)?.trim() ?: error("Нет $name в download-info")
        val host = tag("host"); val p = tag("path"); val ts = tag("ts"); val s = tag("s")
        val sign = MessageDigest.getInstance("MD5").digest(("XGRlBW9FXlekgbPrRHuSiA" + p.removePrefix("/") + s).toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) }
        return "https://$host/get-mp3/$sign/$ts$p" to "https://$host/get-mp3/$s/$ts$p"
    }
    fun streamUrl(track: OnlineTrack, settings: AppSettings): String = when(track.source) {
        "yandex" -> yandexUrls(track.id, settings.yandexToken).first
        "muzofond" -> track.id
        "archive" -> { val p = track.id.split('|', limit = 2); require(p.size == 2); archiveUrl(p[0], p[1]) }
        "jamendo" -> track.url?.takeIf { it.isNotBlank() } ?: error("Нет ссылки на трек")
        else -> error("Неизвестный источник")
    }
    private fun writeId3(file: File, track: OnlineTrack) {
        val tagged = File.createTempFile("plastinka_tagged_", ".mp3", file.parentFile)
        try {
            file.inputStream().buffered().use { input ->
                input.mark(10)
                val header = ByteArray(10)
                val count = input.readNBytesCompat(header)
                var skip = 0L
                if (count >= 3 && header[0] == 0x49.toByte() && header[1] == 0x44.toByte() && header[2] == 0x33.toByte()) {
                    require(count == 10 && (6..9).all { header[it].toInt() and 0x80 == 0 })
                    val size = (6..9).fold(0L) { value, i -> (value shl 7) or (header[i].toLong() and 0x7f) }
                    skip = 10 + size + if (header[5].toInt() and 0x10 != 0) 10 else 0
                    require(skip <= file.length())
                }
                input.reset()
                var remaining = skip
                while (remaining > 0) {
                    val skipped = input.skip(remaining)
                    if (skipped <= 0) error("Incomplete ID3 tag")
                    remaining -= skipped
                }
                val frames = java.io.ByteArrayOutputStream()
                java.io.DataOutputStream(frames).use { out ->
                    for ((id, text) in listOf("TIT2" to track.title, "TPE1" to track.artist, "TALB" to track.album)) {
                        if (text.isBlank()) continue
                        val bytes = text.toByteArray(Charsets.UTF_16LE)
                        out.writeBytes(id); out.writeInt(bytes.size + 5); out.writeShort(0)
                        out.write(byteArrayOf(1, 0xff.toByte(), 0xfe.toByte())); out.write(bytes); out.writeShort(0)
                    }
                }
                val size = frames.size()
                require(size <= 0x0fffffff)
                tagged.outputStream().buffered().use { out ->
                    out.write(byteArrayOf(0x49, 0x44, 0x33, 3, 0, 0))
                    out.write(byteArrayOf((size shr 21).toByte(), (size shr 14 and 0x7f).toByte(), (size shr 7 and 0x7f).toByte(), (size and 0x7f).toByte()))
                    frames.writeTo(out)
                    input.copyTo(out)
                }
            }
            check(tagged.renameTo(file)) { "Failed to replace temporary file" }
        } finally { tagged.delete() }
    }

    private fun java.io.InputStream.readNBytesCompat(buffer: ByteArray): Int {
        var count = 0
        while (count < buffer.size) {
            val read = read(buffer, count, buffer.size - count)
            if (read < 0) break
            count += read
        }
        return count
    }

    fun download(track: OnlineTrack, settings: AppSettings, context: Context): Long? {
        val urls = if (track.source == "yandex") yandexUrls(track.id, settings.yandexToken).toList() else listOf(streamUrl(track, settings))
        val tmp = File.createTempFile("plastinka_", ".mp3", context.cacheDir)
        try {
            var failure: Exception? = null; var success = false
            for (url in urls) {
                val c = connection(url)
                try {
                    if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}")
                    if (track.source == "yandex" && !c.contentType.orEmpty().startsWith("audio/", true) && !c.contentType.orEmpty().startsWith("application/octet-stream", true)) error("Сервер не вернул аудио")
                    c.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }; success = true; break
                } catch (e: Exception) { failure = e } finally { c.disconnect() }
            }
            if (!success) throw failure ?: IllegalStateException("Не удалось загрузить")
            try { writeId3(tmp, track) } catch (_: Exception) { /* Keep the original download on tagging failure. */ }
            val name = "${track.artist} - ${track.title}.mp3".replace(Regex("[/\\\\:*?\"<>|]"), "_")
            if (Build.VERSION.SDK_INT >= 29) {
                val v = ContentValues().apply { put(MediaStore.Audio.Media.DISPLAY_NAME, name); put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg"); put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/Plastinka"); put(MediaStore.Audio.Media.TITLE, track.title); put(MediaStore.Audio.Media.ARTIST, track.artist); put(MediaStore.Audio.Media.ALBUM, track.album); put(MediaStore.Audio.Media.IS_PENDING, 1) }
                val uri = context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v) ?: error("Не удалось сохранить")
                try {
                    (context.contentResolver.openOutputStream(uri, "w") ?: error("Не удалось открыть файл")).use { out -> tmp.inputStream().use { it.copyTo(out) } }
                    v.clear(); v.put(MediaStore.Audio.Media.IS_PENDING, 0); context.contentResolver.update(uri, v, null, null)
                    v.clear()
                    if (track.title.isNotBlank()) v.put(MediaStore.Audio.Media.TITLE, track.title)
                    if (track.artist.isNotBlank()) v.put(MediaStore.Audio.Media.ARTIST, track.artist)
                    if (track.album.isNotBlank()) v.put(MediaStore.Audio.Media.ALBUM, track.album)
                    if (v.size() > 0) context.contentResolver.update(uri, v, null, null)
                } catch (e: Exception) { context.contentResolver.delete(uri, null, null); throw e }
                return ContentUris.parseId(uri)
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), "Plastinka"); dir.mkdirs(); val out = File(dir, name); tmp.copyTo(out, true)
                var result: Long? = null
                MediaScannerConnection.scanFile(context, arrayOf(out.path), arrayOf("audio/mpeg")) { _, scanned ->
                    context.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Audio.Media._ID), "${MediaStore.Audio.Media.DATA}=?", arrayOf<String>(out.path), null)?.use { if (it.moveToFirst()) result = it.getLong(0) }
                }
                return result
            }
        } finally { tmp.delete() }
    }
    fun deleteTrack(context: Context, mediaId: Long): Boolean = try {
        context.contentResolver.delete(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, mediaId), null, null) > 0
    } catch (_: Exception) { false }
}
