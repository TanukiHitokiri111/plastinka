package ru.tanukihitokiri.plastinka

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.media3.common.Player
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.tanukihitokiri.plastinka.data.CoverLoader
import ru.tanukihitokiri.plastinka.ui.theme.Design
import ru.tanukihitokiri.plastinka.ui.AltSourceSheet

@Composable fun PlayerApp(controller: PlayerController) {
    var expanded by remember { mutableStateOf(false) }; BackHandler(expanded) { expanded = false }
    var altTrack by remember { mutableStateOf<ru.tanukihitokiri.plastinka.data.Track?>(null) }
    val track = controller.queue.getOrNull(controller.currentIndex)
    var tab by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshMessage by remember { mutableStateOf("") }
    val refresh: () -> Unit = { scope.launch {
        refreshMessage = "Обновление медиатеки…"
        refreshMessage = try { withContext(Dispatchers.IO) { val library = ru.tanukihitokiri.plastinka.data.MediaLibrary(context.applicationContext); library.scan(); library.load() }; "Медиатека обновлена" } catch(e: Exception) { "Ошибка обновления: ${e.localizedMessage}" }
        android.widget.Toast.makeText(context, refreshMessage, android.widget.Toast.LENGTH_SHORT).show()
    } }
    if (altTrack != null) AltSourceSheet(altTrack!!, controller) { altTrack = null }
    else if(expanded && track != null) NowPlaying(controller, onAltSource = { expanded = false; altTrack = it }) { expanded = false } else Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when(tab) { 0 -> LibraryScreen(controller, onAltSource = { altTrack = it }); 1 -> ru.tanukihitokiri.plastinka.ui.SoundScreen(controller); 2 -> ru.tanukihitokiri.plastinka.ui.OnlineScreen(controller); 3 -> ru.tanukihitokiri.plastinka.ui.WaveScreen(controller); else -> ru.tanukihitokiri.plastinka.ui.SettingsScreen(controller, refresh) }
        }
        if(track != null) Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 6.dp).height(76.dp).clip(RoundedCornerShape(Design.mini)).background(Design.high.copy(alpha=.92f)).border(1.dp, Color.White.copy(alpha=.07f), RoundedCornerShape(Design.mini))) {
            Row(Modifier.fillMaxSize().padding(start = 11.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).clickable { expanded = true }, verticalAlignment = Alignment.CenterVertically) { CoverArt(track, Modifier.size(46.dp), Design.miniCover, 20.sp); Spacer(Modifier.width(11.dp)); Column(Modifier.weight(1f)) { Text(track.title, style = MaterialTheme.typography.labelLarge, maxLines=1, overflow=TextOverflow.Ellipsis); Text(track.artist, color=Design.muted, style=MaterialTheme.typography.labelSmall, maxLines=1, overflow=TextOverflow.Ellipsis) } }
                Box(Modifier.size(40.dp).background(Design.primary, CircleShape).clickable { controller.togglePlay() }, contentAlignment=Alignment.Center) { Text(if(controller.isPlaying) "Ⅱ" else "▶", color=Design.onPrimary, fontSize=21.sp, fontWeight=FontWeight.Bold) }
                Box(Modifier.size(48.dp).clickable { controller.next() }, contentAlignment=Alignment.Center) { Text("⏭", color=Design.text, fontSize=22.sp) }
            }
            Box(Modifier.align(Alignment.TopStart).fillMaxWidth().height(2.dp).background(Design.progressInactive)) { Box(Modifier.fillMaxWidth((controller.positionMs.toFloat()/controller.durationMs.coerceAtLeast(1)).coerceIn(0f,1f)).fillMaxHeight().background(Brush.horizontalGradient(listOf(Design.primary, Design.secondary)))) }
        }
        HorizontalDivider(color=Design.outline)
        Row(Modifier.fillMaxWidth().height(64.dp).background(Design.surface),verticalAlignment=Alignment.CenterVertically) {
            listOf("♪" to "Треки", "≡" to "Звук", "☁" to "Онлайн", "∿" to "Волна", "⚙" to "Настройки").forEachIndexed { index, item ->
                Column(Modifier.weight(1f).fillMaxHeight().clickable { tab=index },horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                    val color=if(tab==index) Design.primary else Design.muted
                    Text(item.first,color=color,fontSize=23.sp); Text(item.second,color=color,style=MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun NowPlaying(c: PlayerController, onAltSource: (ru.tanukihitokiri.plastinka.data.Track) -> Unit = {}, close: () -> Unit) {
    val track = c.queue.getOrNull(c.currentIndex) ?: return
    val context = LocalContext.current
    val tint by produceState(Design.primary.copy(alpha=.5f), track.albumId, track.path) { value = withContext(Dispatchers.IO) { val image = CoverLoader.load(context.applicationContext, track.albumId, track.path); if(image == null) Design.primary.copy(alpha=.5f) else { val bitmap = image.asAndroidBitmap(); var r=0L; var g=0L; var b=0L; var n=0; for(y in 0 until bitmap.height step (bitmap.height/24).coerceAtLeast(1)) for(x in 0 until bitmap.width step (bitmap.width/24).coerceAtLeast(1)) { val pixel=bitmap.getPixel(x,y); r+=android.graphics.Color.red(pixel); g+=android.graphics.Color.green(pixel); b+=android.graphics.Color.blue(pixel); n++ }; Color((r/n).toInt(),(g/n).toInt(),(b/n).toInt()) } } }
    val animatedTint by animateColorAsState(tint, tween(500), label="cover tint")
    var dragging by remember { mutableStateOf(false) }; var seek by remember { mutableFloatStateOf(0f) }; var favorite by remember(track.mediaId, c.favoritesVersion) { mutableStateOf(c.isFavorite(track.mediaId)) }; var showQueue by remember { mutableStateOf(false) }
    if (showQueue) { ru.tanukihitokiri.plastinka.ui.QueueScreen(c) { showQueue = false }; return }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(animatedTint.copy(alpha=.85f), Design.playerBackground), endY=1400f)).verticalScroll(rememberScrollState()).padding(horizontal=25.dp), horizontalAlignment=Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().height(58.dp), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween) { Text("⌄", Modifier.clickable { close() }.padding(8.dp), fontSize=30.sp); Text("Сейчас играет", style=MaterialTheme.typography.labelLarge); Text("⋮", Modifier.clickable { showQueue = true }.padding(8.dp), fontSize=24.sp) }
        Spacer(Modifier.height(24.dp))
        CoverArt(track, Modifier.fillMaxWidth().aspectRatio(1f).shadow(24.dp, RoundedCornerShape(Design.hero)), Design.hero, 100.sp)
        Spacer(Modifier.height(30.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(track.title, style=MaterialTheme.typography.headlineMedium, maxLines=1, overflow=TextOverflow.Ellipsis); Text(track.artist, style=MaterialTheme.typography.titleMedium, color=Design.muted, maxLines=1, overflow=TextOverflow.Ellipsis) }; Text(if(favorite) "♥" else "♡", Modifier.clickable { favorite=!favorite; c.toggleFavorite(track.mediaId) }.padding(8.dp), color=if(favorite) Design.secondary else Design.muted, fontSize=30.sp) }
        Text("⇄  Заменить из другого источника", Modifier.background(Design.surface, RoundedCornerShape(20.dp)).clickable { onAltSource(track) }.padding(horizontal=16.dp, vertical=10.dp), color=Design.primary, style=MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(21.dp))
        val max = c.durationMs.coerceAtLeast(1).toFloat()
        Slider(value=(if(dragging) seek else c.positionMs.toFloat()).coerceIn(0f,max), onValueChange={dragging=true; seek=it}, onValueChangeFinished={c.seekTo(seek.toLong()); dragging=false}, valueRange=0f..max, colors=SliderDefaults.colors(thumbColor=Design.primary, activeTrackColor=Color.Transparent, inactiveTrackColor=Color.Transparent), track = {
            Box(Modifier.fillMaxWidth().height(4.dp).background(Design.progressInactive, CircleShape)) {
                Box(Modifier.fillMaxWidth(((if (dragging) seek else c.positionMs.toFloat()) / max).coerceIn(0f, 1f)).fillMaxHeight().background(Brush.horizontalGradient(listOf(Design.primary, Design.secondary)), CircleShape))
            }
        })
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween) { Text(time(if(dragging) seek.toLong() else c.positionMs), style=MaterialTheme.typography.labelSmall, color=Design.muted); Text(time(c.durationMs), style=MaterialTheme.typography.labelSmall, color=Design.muted) }
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween) {
            Control("⤨", c.shuffle, c::setShuffle); Control("⏮", true, c::prev, 29.sp, Design.text)
            Box(Modifier.size(78.dp).background(Design.primary, CircleShape).clickable { c.togglePlay() }, contentAlignment=Alignment.Center) { Text(if(c.isPlaying) "Ⅱ" else "▶", color=Design.onPrimary, fontSize=34.sp, fontWeight=FontWeight.Bold) }
            Control("⏭", true, c::next, 29.sp, Design.text); Control(if(c.repeatMode==Player.REPEAT_MODE_ONE) "↻¹" else "↻", c.repeatMode!=Player.REPEAT_MODE_OFF, c::cycleRepeat)
        }
        Spacer(Modifier.height(33.dp)); Text("☰  Очередь воспроизведения  ${c.queue.size}", Modifier.background(Color.White.copy(alpha=.04f), CircleShape).clickable { showQueue=true }.padding(horizontal=20.dp, vertical=12.dp), style=MaterialTheme.typography.bodySmall, color=Design.text); Spacer(Modifier.height(24.dp))
    }
}
@Composable private fun Control(symbol:String, active:Boolean, onClick:()->Unit, size:TextUnit=23.sp, activeColor:Color=Design.primary) { Column(Modifier.size(48.dp).clickable(onClick=onClick), horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.Center) { Text(symbol, fontSize=size, color=if(active) activeColor else Design.muted); if(active && activeColor==Design.primary) Box(Modifier.size(4.dp).background(Design.primary, CircleShape)) } }
private fun time(ms:Long):String { val s=ms.coerceAtLeast(0)/1000; return "%02d:%02d".format(s/60,s%60) }
