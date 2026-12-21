package ru.tanukihitokiri.plastinka.data

import android.content.Context
import androidx.compose.runtime.*

class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("plastinka_settings", Context.MODE_PRIVATE)
    var yandexToken by mutableStateOf(prefs.getString("yandexToken", "") ?: ""); private set
    @JvmName("saveYandexToken") fun setYandexToken(value: String) { yandexToken = value.trim(); prefs.edit().putString("yandexToken", yandexToken).apply() }
    var jamendoClientId by mutableStateOf(prefs.getString("jamendoClientId", "") ?: ""); private set
    @JvmName("saveJamendoClientId") fun setJamendoClientId(value: String) { jamendoClientId = value.trim(); prefs.edit().putString("jamendoClientId", jamendoClientId).apply() }
    var accent by mutableStateOf(prefs.getString("accent", "green") ?: "green")
        private set
    var gapless by mutableStateOf(prefs.getBoolean("gapless", true))
        private set
    var fadeInOut by mutableStateOf(prefs.getBoolean("fadeInOut", false))
        private set
    var hideShort by mutableStateOf(prefs.getBoolean("hideShort", false))
        private set
    var sleepDeadlineMs by mutableLongStateOf(prefs.getLong("sleepDeadlineMs", 0L))
        private set
    var lastTrackId by mutableLongStateOf(prefs.getLong("lastTrackId", 0L)); private set
    var lastPositionMs by mutableLongStateOf(prefs.getLong("lastPositionMs", 0L)); private set
    fun savePlayback(id: Long, position: Long) {
        lastTrackId = id; lastPositionMs = position.coerceAtLeast(0L)
        prefs.edit().putLong("lastTrackId", lastTrackId).putLong("lastPositionMs", lastPositionMs).apply()
    }
    @JvmName("saveAccent") fun setAccent(value: String) { accent = value; prefs.edit().putString("accent", value).apply() }
    @JvmName("saveGapless") fun setGapless(value: Boolean) { gapless = value; prefs.edit().putBoolean("gapless", value).apply() }
    @JvmName("saveFadeInOut") fun setFadeInOut(value: Boolean) { fadeInOut = value; prefs.edit().putBoolean("fadeInOut", value).apply() }
    @JvmName("saveHideShort") fun setHideShort(value: Boolean) { hideShort = value; prefs.edit().putBoolean("hideShort", value).apply() }
    @JvmName("saveSleepDeadline") fun setSleepDeadline(value: Long) { sleepDeadlineMs = value; prefs.edit().putLong("sleepDeadlineMs", value).apply() }
}