package ru.tanukihitokiri.plastinka

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import ru.tanukihitokiri.plastinka.search.FuzzySearch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.tanukihitokiri.plastinka.data.MediaLibrary
import ru.tanukihitokiri.plastinka.data.Track
import ru.tanukihitokiri.plastinka.search.fuzzyFilter
import ru.tanukihitokiri.plastinka.ui.theme.*

class MainActivity : ComponentActivity() {
    private lateinit var controller: PlayerController
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); controller = PlayerController(applicationContext); Design.accent = controller.settings.accent; window.statusBarColor = Design.background.toArgb(); window.navigationBarColor = Design.background.toArgb(); setContent { PlastinkaTheme { Surface(Modifier.fillMaxSize(), color = Design.background) { PlayerApp(controller) } } } }
    override fun onDestroy() { controller.release(); super.onDestroy() }
}

@Composable
fun LibraryScreen(controller: PlayerController, modifier: Modifier = Modifier, onAltSource: (Track) -> Unit = {}) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val library = remember { MediaLibrary(context.applicationContext) }
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember { mutableStateOf(context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }; var scanning by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }; var query by remember { mutableStateOf("") }; var favoritesOnly by remember { mutableStateOf(false) }; var sort by remember { mutableStateOf("По умолчанию") }; var sortMenu by remember { mutableStateOf(false) }
    fun refresh() { if (!scanning) scope.launch { scanning = true; error = null; try { tracks = withContext(Dispatchers.IO) { library.scan(); library.load() } } catch(e: Exception) { error = "Не удалось загрузить музыку: ${e.localizedMessage}" } finally { scanning = false } } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(granted) { if (granted) refresh() else launcher.launch(permission) }
    LaunchedEffect(controller.libraryVersion) { if (granted && controller.libraryVersion > 0) refresh() }
    val hideShort = controller.settings.hideShort
    val favoritesVersion = controller.favoritesVersion
    val filtered = remember(tracks, query, favoritesOnly, sort, hideShort, favoritesVersion) {
        val base = tracks.filter { (!hideShort || it.durationMs >= 30000) && (!favoritesOnly || controller.isFavorite(it.mediaId)) }
        val result = fuzzyFilter(base, query)
        when (sort) { "По названию" -> result.sortedBy { it.title.lowercase() }; "По исполнителю" -> result.sortedBy { it.artist.lowercase() }; "По длительности" -> result.sortedBy { it.durationMs }; else -> result }
    }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp).height(73.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (query.isEmpty()) "Пластинка" else "Поиск", style = if (query.isEmpty()) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineMedium)
            TextButton(onClick = { if (granted) refresh() else launcher.launch(permission) }, enabled = !scanning) { Text("⟳  Обновить", style = MaterialTheme.typography.labelMedium) }
        }
        Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(50.dp).border(1.dp, if (query.isNotEmpty()) Design.primary.copy(alpha=.5f) else Design.surface, RoundedCornerShape(Design.search)).background(Design.surface, RoundedCornerShape(Design.search)).padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("⌕", color = if(query.isNotEmpty()) Design.primary else Design.muted, fontSize = 25.sp); Spacer(Modifier.width(11.dp))
            BasicTextField(query, { query = it }, modifier = Modifier.weight(1f), singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(color = Design.text), cursorBrush = SolidColor(Design.primary), decorationBox = { inner -> Box { if(query.isEmpty()) Text("Поиск треков и исполнителей", color = Design.muted, style = MaterialTheme.typography.bodyMedium); inner() } })
            if(query.isNotEmpty()) Text("✕", Modifier.clickable { query = "" }.padding(8.dp), color = Design.muted)
        }
        if(query.isNotEmpty()) Text("✧  Нашли похожее", Modifier.padding(start = 24.dp, top = 15.dp), color = Design.muted, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 7.dp).height(36.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = !favoritesOnly, onClick = { favoritesOnly = false }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Design.primary, selectedLabelColor = Design.onPrimary), label = { Text("Все") })
            Spacer(Modifier.width(8.dp)); FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = true }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Design.primary, selectedLabelColor = Design.onPrimary), label = { Text("♥ Избранное") })
            Spacer(Modifier.weight(1f)); Box { Text("☰", Modifier.clickable { sortMenu = true }.padding(8.dp), color = Design.muted); DropdownMenu(sortMenu, { sortMenu = false }) { listOf("По умолчанию", "По названию", "По исполнителю", "По длительности").forEach { option -> DropdownMenuItem({ Text(option) }, onClick = { sort = option; sortMenu = false }) } } }
        }
        when { scanning -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally)); !granted -> Text("Для поиска музыки необходимо разрешение на доступ к аудиофайлам", Modifier.padding(20.dp)); error != null -> Text(error!!, Modifier.padding(20.dp), color = MaterialTheme.colorScheme.error); else -> LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 132.dp)) {
            items(filtered, key = { it.mediaId }) { track ->
                val active = controller.queue.getOrNull(controller.currentIndex)?.mediaId == track.mediaId
                Row(Modifier.fillMaxWidth().height(68.dp).background(if(active) Design.active else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(Design.activeRow)).clickable { controller.playQueue(filtered, filtered.indexOf(track)) }.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CoverArt(track, Modifier.size(48.dp), Design.listCover, TextUnit.Unspecified); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { Text(highlightMatches(track.title, query), color = if(active) Design.primary else Design.text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis); Spacer(Modifier.height(4.dp)); val seconds = track.durationMs.coerceAtLeast(0)/1000; Text(highlightMatches("${track.artist} · ${seconds/60}:${(seconds%60).toString().padStart(2,'0')}", query), color = Design.muted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    if (controller.isFavorite(track.mediaId)) Text("♥", Modifier.clickable { controller.toggleFavorite(track.mediaId) }.padding(8.dp), color = Design.secondary, fontSize = 24.sp) else Text("♡", Modifier.clickable { controller.toggleFavorite(track.mediaId) }.padding(8.dp), color = Design.muted, fontSize = 24.sp)
                    Text("⇄", Modifier.clickable { onAltSource(track) }.padding(8.dp), color = Design.primary, fontSize = 22.sp)
                    if(active) Equalizer(controller.isPlaying)
                }
            }
            if(filtered.isEmpty()) item { Text("Музыка не найдена", Modifier.padding(20.dp), color = Design.muted) }
            if(query.isNotEmpty()) item { Column(Modifier.padding(start = 8.dp, top = 22.dp)) { HorizontalDivider(color = Design.outline); Spacer(Modifier.height(20.dp)); Text("Попробуйте поискать", color = Design.muted, style = MaterialTheme.typography.bodySmall); Spacer(Modifier.height(12.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("плейбой", "викенд", "кино").forEach { hint -> Text(hint, Modifier.background(Design.surface, CircleShape).clickable { query = hint }.padding(horizontal = 13.dp, vertical = 9.dp), color = Design.text, style = MaterialTheme.typography.bodySmall) } } } }
        } }
    }
}
private fun highlightMatches(text: String, query: String) = buildAnnotatedString {
    append(text)
    if (query.isBlank()) return@buildAnnotatedString
    val normalized = StringBuilder()
    val positions = mutableListOf<Int>()
    text.forEachIndexed { index, char ->
        val part = FuzzySearch.plain(char.toString())
        normalized.append(part)
        repeat(part.length) { positions.add(index) }
    }
    query.split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { token ->
        val needle = FuzzySearch.plain(token)
        if (needle.isNotEmpty()) {
            var start = normalized.indexOf(needle)
            while (start >= 0) {
                addStyle(SpanStyle(color = Design.primary), positions[start], positions[start + needle.length - 1] + 1)
                start = normalized.indexOf(needle, start + needle.length)
            }
        }
    }
}
@Composable private fun Equalizer(playing: Boolean) { val transition = rememberInfiniteTransition(label = "eq"); val phase by transition.animateFloat(0.35f, 1f, infiniteRepeatable(tween(700, easing = EaseInOut), RepeatMode.Reverse), label = "phase"); Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) { listOf(12,18,9,14).forEachIndexed { i,h -> Box(Modifier.width(3.dp).height((h * if(playing) { if(i%2==0) phase else 1.35f-phase } else .35f).dp).background(if (i % 2 == 0) Design.primary else Design.secondary, CircleShape)) } } }
