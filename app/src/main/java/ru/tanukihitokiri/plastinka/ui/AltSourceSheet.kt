package ru.tanukihitokiri.plastinka.ui

import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.tanukihitokiri.plastinka.PlayerController
import ru.tanukihitokiri.plastinka.data.Track
import ru.tanukihitokiri.plastinka.online.*
import ru.tanukihitokiri.plastinka.ui.theme.Design

private fun clean(s: String) = s.replace(Regex("\\([^)]*\\)|\\[[^]]*\\]"), " ").replace(Regex("\\s+"), " ").trim()
private fun badge(t: OnlineTrack): String? = t.mark?.let { if (it == "explicit") "без цензуры" else if (it == "clean") "цензура?" else null } ?: when {
    Regex("(?i)\\b(explicit|dirty|uncensored)\\b").containsMatchIn(t.title) -> "без цензуры"
    Regex("(?i)\\b(clean|censored|radio edit|edited)\\b").containsMatchIn(t.title) -> "цензура?"
    else -> null
}

@Composable fun AltSourceSheet(track: Track, controller: PlayerController, onClose: () -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope(); val settings = controller.settings
    var query by remember { mutableStateOf("${clean(track.artist)} ${clean(track.title)}") }
    var results by remember { mutableStateOf<List<SourceResult>>(emptyList()) }; var loading by remember { mutableStateOf(true) }; var busy by remember { mutableStateOf(false) }
    fun search() { scope.launch { loading = true; results = withContext(Dispatchers.IO) { OnlineSources.searchAll(query, settings) }; loading = false } }
    LaunchedEffect(Unit) { search() }
    Column(Modifier.fillMaxSize().background(Design.background).padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(top=14.dp,bottom=12.dp), verticalAlignment=Alignment.CenterVertically) { Text("‹", Modifier.clickable(onClick=onClose).padding(8.dp), fontSize=32.sp); Text("Другой источник", style=MaterialTheme.typography.titleLarge) }
        Text("Сейчас", color=Design.muted, style=MaterialTheme.typography.labelMedium); Text(track.title, style=MaterialTheme.typography.titleMedium); Text("${track.artist} · ${track.durationMs/1000/60}:${(track.durationMs/1000%60).toString().padStart(2,'0')}", color=Design.muted)
        Spacer(Modifier.height(12.dp)); Row(verticalAlignment=Alignment.CenterVertically) { BasicTextField(query,{query=it},Modifier.weight(1f).background(Design.surface,RoundedCornerShape(14.dp)).padding(13.dp),singleLine=true,textStyle=MaterialTheme.typography.bodyMedium.copy(color=Design.text),cursorBrush=SolidColor(Design.primary)); TextButton({ search() }, enabled=!loading) { Text("Найти") } }
        if (loading) Text("Ищу по источникам…", Modifier.padding(16.dp), color=Design.muted)
        else if (results.flatMap { it.tracks }.isEmpty()) Text("Ничего не нашлось", Modifier.padding(16.dp), color=Design.muted)
        else LazyColumn(Modifier.weight(1f)) {
            val ordered = results.flatMap { r -> r.tracks.map { r.source to it } }.sortedWith(compareBy({ if (badge(it.second) == "цензура?") 1 else 0 }, { it.second.duration?.let { d -> kotlin.math.abs(d*1000-track.durationMs) } ?: Long.MAX_VALUE }))
            items(ordered.size) { i -> val (source,cand)=ordered[i]; val b=badge(cand); Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(cand.title, style=MaterialTheme.typography.bodyLarge); if(b!=null) Text(b, color=if(b=="цензура?") Color(0xFFFF9F43) else Design.primary, style=MaterialTheme.typography.labelSmall); Text("${cand.artist} · ${cand.duration?.let { "%02d:%02d".format(it/60,it%60) } ?: "--:--"}", color=Design.muted, style=MaterialTheme.typography.bodySmall); Text(source.title + if(!source.full) " · 30 с" else "", color=Design.muted, style=MaterialTheme.typography.labelSmall) }; TextButton(enabled=!busy, onClick={ busy=true; scope.launch { try { val id=withContext(Dispatchers.IO){OnlineSources.download(cand,settings,context.applicationContext)} ?: error("Не удалось скачать"); val was=controller.isFavorite(track.mediaId); if(was) controller.toggleFavorite(id); OnlineSources.deleteTrack(context,track.mediaId); controller.bumpLibrary(); Toast.makeText(context,"Заменено: ${cand.title}",Toast.LENGTH_SHORT).show(); onClose() } catch(e:Exception){ Toast.makeText(context,"Ошибка: ${e.localizedMessage}",Toast.LENGTH_LONG).show() } finally {busy=false} } }) { Text(if(busy) "…" else "Заменить") } } }
        }
        results.filter { it.error != null }.forEach { Text("Не ответил: ${it.source.title} — ${it.error}", color=Design.muted, style=MaterialTheme.typography.labelSmall, modifier=Modifier.padding(vertical=2.dp)) }
    }
}
