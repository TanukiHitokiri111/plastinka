package ru.tanukihitokiri.plastinka

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import kotlinx.coroutines.*
import ru.tanukihitokiri.plastinka.data.Track
import ru.tanukihitokiri.plastinka.audio.SoundController

class PlayerController(context: Context) {
    private val player = ExoPlayer.Builder(context.applicationContext).build().apply {
        setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
    }
    private var fadeFactor = 1f
    private var gain = 1f
    val settings = ru.tanukihitokiri.plastinka.data.AppSettings(context)
    val sound = SoundController(context) { gain = it; player.volume = gain * fadeFactor }
    private var fadeJob: Job? = null
    private var sleepJob: Job? = null
    var sleepRemainingMin by mutableStateOf(0); private set
    private fun startPlayback() {
        fadeJob?.cancel()
        if (settings.fadeInOut) {
            fadeFactor = 0f; player.volume = 0f; player.play()
            fadeJob = scope.launch { for (step in 1..20) { delay(20); fadeFactor = step / 20f; player.volume = gain * fadeFactor } }
        } else { fadeFactor = 1f; player.volume = gain; player.play() }
    }
    private fun pausePlayback() {
        fadeJob?.cancel()
        if (settings.fadeInOut && player.isPlaying) fadeJob = scope.launch {
            val start = fadeFactor
            for (step in 1..20) { delay(20); fadeFactor = start * (1f - step / 20f); player.volume = gain * fadeFactor }
            player.pause(); fadeFactor = 1f; player.volume = gain
        } else { player.pause(); fadeFactor = 1f; player.volume = gain }
    }
    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel(); sleepJob = null
        val deadline = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        settings.setSleepDeadline(deadline)
        restoreSleepTimer()
    }
    private fun restoreSleepTimer() {
        val end = settings.sleepDeadlineMs
        if (end <= System.currentTimeMillis()) { if (end != 0L) settings.setSleepDeadline(0); sleepRemainingMin = 0; return }
        sleepRemainingMin = ((end - System.currentTimeMillis() + 59_999) / 60_000).toInt()
        sleepJob = scope.launch {
            while (true) { val remaining = end - System.currentTimeMillis(); if (remaining <= 0) break; sleepRemainingMin = ((remaining + 59_999) / 60_000).toInt(); delay(minOf(remaining, 1000L)) }
            fadeJob?.cancel(); player.pause(); sleepRemainingMin = 0; settings.setSleepDeadline(0); sleepJob = null
        }
    }
    fun removeFromQueue(index: Int) { if (index !in queue.indices) return; queue = queue.toMutableList().apply { removeAt(index) }; player.removeMediaItem(index); sync() }
    fun skipTo(index: Int) { if (index !in queue.indices) return; player.seekToDefaultPosition(index); startPlayback(); sync() }
    fun clearQueue() { queue = emptyList(); player.clearMediaItems(); sync() }
    fun shuffleQueue() {
        if (queue.size < 2 || currentIndex !in queue.indices) return
        val current = currentIndex
        val order = listOf(current) + queue.indices.filter { it != current }.shuffled()
        val items = order.map { player.getMediaItemAt(it) }
        val position = player.currentPosition
        queue = order.map { queue[it] }
        player.shuffleModeEnabled = false
        player.setMediaItems(items, 0, position); player.prepare(); startPlayback(); sync()
    }
    private fun mediaItem(track: Track): MediaItem = if (track.url != null) {
        MediaItem.Builder().setUri(track.url).setMediaId("remote:" + track.url)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).build()).build()
    } else {
        MediaItem.Builder().setUri(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, track.mediaId))
            .setMediaId(track.mediaId.toString()).setMediaMetadata(MediaMetadata.Builder().setTitle(track.title).setArtist(track.artist).apply { track.albumId?.let { setArtworkUri(ContentUris.withAppendedId(android.net.Uri.parse("content://media/external/audio/albumart"), it)) } }.build()).build()
    }
    private val session = MediaSession.Builder(context.applicationContext, player).build()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val favoritesLibrary = ru.tanukihitokiri.plastinka.data.MediaLibrary(context.applicationContext)
    var libraryVersion by mutableStateOf(0); private set
    fun bumpLibrary() { libraryVersion++ }
    var favoritesVersion by mutableStateOf(0); private set
    fun isFavorite(id: Long) = favoritesLibrary.isFavorite(id)
    fun toggleFavorite(id: Long) { favoritesLibrary.setFavorite(id, !favoritesLibrary.isFavorite(id)); favoritesVersion++ }
    var queue by mutableStateOf<List<Track>>(emptyList()); private set
    var currentIndex by mutableStateOf(-1); private set
    var isPlaying by mutableStateOf(false); private set
    var positionMs by mutableStateOf(0L); private set
    var durationMs by mutableStateOf(0L); private set
    var shuffle by mutableStateOf(false); private set
    var repeatMode by mutableStateOf(Player.REPEAT_MODE_OFF); private set
    private var ticker: Job? = null
    fun setGapless(enabled: Boolean) { settings.setGapless(enabled); player.pauseAtEndOfMediaItems = !enabled }
    init {
        player.pauseAtEndOfMediaItems = !settings.gapless
        restoreSleepTimer()
        val saved = settings.lastTrackId
        if (saved > 0L) {
            val track = favoritesLibrary.load().firstOrNull { it.mediaId == saved }
            if (track != null) {
                queue = listOf(track)
                player.setMediaItem(mediaItem(track))
                player.prepare()
                player.seekTo(settings.lastPositionMs)
                sync()
            }
        }
        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) { sound.attach(audioSessionId) }
            override fun onEvents(player: Player, events: Player.Events) {
                sync()
                if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION) || events.contains(Player.EVENT_IS_PLAYING_CHANGED) || events.contains(Player.EVENT_POSITION_DISCONTINUITY)) savePosition()
            }
        })
    }
    private fun savePosition() {
        val id = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        if (id > 0) settings.savePlayback(id, player.currentPosition)
    }
    private fun sync() {
        currentIndex = if (queue.isEmpty()) -1 else player.currentMediaItemIndex
        isPlaying = player.isPlaying
        positionMs = player.currentPosition.coerceAtLeast(0)
        durationMs = player.duration.takeIf { it > 0 } ?: queue.getOrNull(currentIndex)?.durationMs ?: 0L
        shuffle = player.shuffleModeEnabled
        repeatMode = player.repeatMode
        if (isPlaying && ticker?.isActive != true) ticker = scope.launch {
            var ticks = 0
            while (isActive && player.isPlaying) { positionMs = player.currentPosition.coerceAtLeast(0); if (++ticks % 10 == 0) savePosition(); delay(500) }
        } else if (!isPlaying) { ticker?.cancel(); ticker = null }
    }
    fun playQueue(tracks: List<Track>, startIndex: Int) {
        if (startIndex !in tracks.indices) return
        queue = tracks.toList()
        val items = tracks.map { track -> mediaItem(track) }
        player.setMediaItems(items, startIndex, 0); player.prepare(); startPlayback(); sync()
    }
    fun togglePlay() { if (player.isPlaying) pausePlayback() else startPlayback() }
    fun next() { player.seekToNextMediaItem() }
    fun prev() { player.seekToPreviousMediaItem() }
    fun seekTo(ms: Long) { player.seekTo(ms.coerceIn(0, durationMs.coerceAtLeast(0))); sync() }
    fun setShuffle() { player.shuffleModeEnabled = !player.shuffleModeEnabled; sync() }
    fun cycleRepeat() { player.repeatMode = when (player.repeatMode) { Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL; Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE; else -> Player.REPEAT_MODE_OFF }; sync() }
    fun release() { scope.cancel(); sound.close(); session.release(); player.release() }
}
