package ru.tanukihitokiri.plastinka.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import ru.tanukihitokiri.plastinka.PlayerController
import ru.tanukihitokiri.plastinka.online.*
import ru.tanukihitokiri.plastinka.ui.theme.Design

@Composable fun OnlineScreen(controller: PlayerController) {
 val context=LocalContext.current; val scope=rememberCoroutineScope(); val settings=controller.settings
 val sources=OnlineSources.list(settings); var selected by remember { mutableStateOf("") }; var query by remember { mutableStateOf("") }
 var tracks by remember { mutableStateOf<List<OnlineTrack>>(emptyList()) }; var loading by remember { mutableStateOf(false) }; var searched by remember { mutableStateOf(false) }; var error by remember { mutableStateOf<String?>(null) }; var downloading by remember { mutableStateOf(setOf<String>()) }; var pending by remember { mutableStateOf<OnlineTrack?>(null) }
 fun download(track:OnlineTrack) { val key=track.source+":"+track.id; if(key in downloading)return; downloading=downloading+key; scope.launch { try { withContext(Dispatchers.IO){OnlineSources.download(track,settings,context.applicationContext)}?.let { Toast.makeText(context,"Сохранено: ${track.title}",Toast.LENGTH_SHORT).show();controller.bumpLibrary() } ?: error("Не удалось сохранить") } catch(e:Exception){Toast.makeText(context,"Ошибка: ${e.localizedMessage}",Toast.LENGTH_LONG).show()} finally {downloading=downloading-key} } }
 val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){ granted -> val track=pending;pending=null;if(granted && track!=null)download(track) else if(!granted)Toast.makeText(context,"Нет разрешения на запись",Toast.LENGTH_SHORT).show() }
 LaunchedEffect(sources) { if (sources.none { it.id == selected }) { selected=sources.firstOrNull()?.id ?: ""; tracks=emptyList(); searched=false } }
 Column(Modifier.fillMaxSize().background(Design.background).padding(horizontal=20.dp)) {
  Text("Онлайн",Modifier.padding(top=22.dp,bottom=14.dp),style=MaterialTheme.typography.displaySmall)
  var section by remember { mutableIntStateOf(0) }
  Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf("Поиск", "Плейлисты").forEachIndexed { index, label -> Text(label, Modifier.background(if(section==index) Design.primary else Design.surface, CircleShape).clickable { section=index }.padding(horizontal=14.dp,vertical=10.dp), color=if(section==index) Design.onPrimary else Design.muted, style=MaterialTheme.typography.labelMedium) } }
  Spacer(Modifier.height(14.dp))
  if(section==1) { PlaylistsScreen(controller) } else {
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) { sources.forEach { source -> val active=selected==source.id; Text(source.title+if(source.full) "" else " · 30 с",Modifier.background(if(active)Design.primary else Design.surface,CircleShape).clickable { selected=source.id;tracks=emptyList();searched=false }.padding(horizontal=14.dp,vertical=10.dp),color=if(active)Design.onPrimary else Design.muted,style=MaterialTheme.typography.labelMedium) } }
  Spacer(Modifier.height(14.dp))
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
   BasicTextField(query,{query=it},Modifier.weight(1f).background(Design.surface,RoundedCornerShape(16.dp)).padding(14.dp),singleLine=true,textStyle=MaterialTheme.typography.bodyMedium.copy(color=Design.text),cursorBrush=SolidColor(Design.primary),decorationBox={inner->Box{if(query.isEmpty())Text("Поиск треков и исполнителей",color=Design.muted,style=MaterialTheme.typography.bodyMedium);inner()}})
   TextButton(onClick={ if(selected.isNotBlank() && query.isNotBlank()) { val src=selected;val q=query;scope.launch { loading=true;error=null;searched=true;try{tracks=withContext(Dispatchers.IO){OnlineSources.search(src,q,settings)}}catch(e:Exception){tracks=emptyList();error="Ошибка поиска: ${e.localizedMessage}"}finally{loading=false} } } }) { Text("Найти") }
  }
  when { loading -> CircularProgressIndicator(Modifier.padding(20.dp)); error!=null -> Text(error!!,Modifier.padding(20.dp),color=Design.muted); searched && tracks.isEmpty() -> Text("Ничего не найдено",Modifier.padding(20.dp),color=Design.muted); else -> LazyColumn { items(tracks) { track -> val key=track.source+":"+track.id; Row(Modifier.fillMaxWidth().padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(track.title,style=MaterialTheme.typography.labelLarge);val duration=track.duration?.let { "%02d:%02d".format(it/60,it%60) } ?: "--:--";Text("${track.artist} · $duration",color=Design.muted,style=MaterialTheme.typography.labelSmall);Text(listOfNotNull(track.quality,track.source).joinToString(" · "),color=Design.muted,style=MaterialTheme.typography.labelSmall) };Box(Modifier.size(44.dp).background(Design.high,CircleShape).clickable { if(Build.VERSION.SDK_INT<29 && context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){pending=track;launcher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)}else download(track) },contentAlignment=Alignment.Center){Text(if(key in downloading)"…" else "⬇",color=Design.primary)} } } } }
  }
 }
}