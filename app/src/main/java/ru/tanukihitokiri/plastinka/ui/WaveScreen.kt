package ru.tanukihitokiri.plastinka.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import ru.tanukihitokiri.plastinka.PlayerController
import ru.tanukihitokiri.plastinka.data.*
import ru.tanukihitokiri.plastinka.online.*
import ru.tanukihitokiri.plastinka.ui.theme.Design

private fun OnlineTrack.asTrack(url: String) = Track(0, title, artist, (duration ?: 0).toLong()*1000, url=url)
private fun fmt(s: Long?) = s?.let { "%02d:%02d".format(it/60,it%60) } ?: "--:--"

@Composable internal fun OnlineTrackList(controller: PlayerController, tracks: List<OnlineTrack>, footer: (@Composable () -> Unit)? = null) {
 val context=LocalContext.current; val scope=rememberCoroutineScope(); var busy by remember { mutableStateOf<Int?>(null) }; var downloading by remember { mutableStateOf(setOf<String>()) }; var pending by remember { mutableStateOf<OnlineTrack?>(null) }
 fun download(t:OnlineTrack){ val key=t.source+":"+t.id; if(key in downloading)return; downloading=downloading+key; scope.launch { try { val id=withContext(Dispatchers.IO){OnlineSources.download(t,controller.settings,context.applicationContext)}; if(id==null) error("Не удалось сохранить"); controller.bumpLibrary(); Toast.makeText(context,"Сохранено: ${t.title}",Toast.LENGTH_SHORT).show() } catch(e:CancellationException){throw e} catch(e:Exception){Toast.makeText(context,"Ошибка: ${e.localizedMessage}",Toast.LENGTH_LONG).show()} finally{downloading=downloading-key} } }
 val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->val t=pending;pending=null;if(granted&&t!=null)download(t) else if(!granted)Toast.makeText(context,"Нет разрешения на запись",Toast.LENGTH_SHORT).show()}
 LazyColumn { items(tracks.size){i-> val t=tracks[i]; val key=t.source+":"+t.id
  Row(Modifier.fillMaxWidth().padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(t.title,style=MaterialTheme.typography.labelLarge);Text("${t.artist} · ${fmt(t.duration?.toLong())}",color=Design.muted,style=MaterialTheme.typography.labelSmall)}
   Text(if(busy==i)"…" else "▶",Modifier.clickable(enabled=busy==null){scope.launch {busy=i;try{val indices=(tracks.indices.take(20).filter{it!=i}.take(19)+i).sorted(); val ready=withContext(Dispatchers.IO){indices.mapNotNull{j->try{j to tracks[j].asTrack(OnlineSources.streamUrl(tracks[j],controller.settings))}catch(e:CancellationException){throw e}catch(e:Exception){null}}};val idx=ready.indexOfFirst{it.first==i};if(idx<0)error("Поток недоступен");controller.playQueue(ready.map{it.second},idx)}catch(e:CancellationException){throw e}catch(e:Exception){Toast.makeText(context,"Ошибка: ${e.localizedMessage}",Toast.LENGTH_LONG).show()}finally{busy=null}}}.padding(12.dp),color=Design.primary)
   Text(if(key in downloading)"…" else "⬇",Modifier.clickable{if(Build.VERSION.SDK_INT<29 && context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){pending=t;launcher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)}else download(t)}.padding(12.dp),color=Design.primary)
  }
 }; if(footer!=null)item{footer()} }
}

@Composable fun WaveScreen(controller: PlayerController) {
 val context=LocalContext.current; val scope=rememberCoroutineScope(); val token=controller.settings.yandexToken
 var tracks by remember(token) { mutableStateOf<List<OnlineTrack>>(emptyList()) }; var batch by remember(token) { mutableStateOf<String?>(null) }; var loading by remember(token) { mutableStateOf(false) }; var error by remember(token) { mutableStateOf<String?>(null) }; var local by remember { mutableStateOf<List<Track>>(emptyList()) }
 fun load(more:Boolean=false){if(loading)return;scope.launch { loading=true; error=null; try { val r=withContext(Dispatchers.IO){YandexLibrary.wave(token,if(more)batch else null)}; tracks=if(more) tracks+r.first else r.first; batch=r.second } catch(e:CancellationException){throw e}catch(e:Exception){error=e.localizedMessage ?: "Ошибка сети"} finally{loading=false} }}
 fun reshuffle(){scope.launch{try{val all=withContext(Dispatchers.IO){MediaLibrary(context.applicationContext).load()};local=(all.filter{it.favorite}+all.filter{!it.favorite}.shuffled()).take(30).shuffled()}catch(e:CancellationException){throw e}catch(e:Exception){error=e.localizedMessage ?: "Ошибка медиатеки"}}}
 LaunchedEffect(token){if(token.isNotBlank())load() else reshuffle()}
 Column(Modifier.fillMaxSize().background(Design.background).padding(horizontal=20.dp)) {
  Text("Моя волна",Modifier.padding(top=22.dp),style=MaterialTheme.typography.displaySmall); Text(if(token.isNotBlank())"Яндекс.Музыка · по твоим вкусам" else "Из твоей медиатеки · по предпочтениям",color=Design.muted)
  Text("⟳  Другая волна",Modifier.padding(vertical=12.dp).clickable{if(token.isNotBlank())load() else reshuffle()},color=Design.primary)
  if(token.isBlank()) Text("Полный поток — с токеном Яндекс.Музыки (Настройки)",color=Design.muted,style=MaterialTheme.typography.bodySmall)
  if(loading)CircularProgressIndicator(); error?.let{Text(it,color=Design.muted)}
  if(token.isNotBlank()) OnlineTrackList(controller,tracks,if(batch!=null) {{Text("Ещё треки",Modifier.clickable(enabled=!loading){load(true)}.padding(18.dp),color=Design.primary)}} else null)
  else LazyColumn { items(local.size){i->val t=local[i];Row(Modifier.fillMaxWidth().clickable{controller.playQueue(local,i)}.padding(vertical=9.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(t.title);Text("${t.artist} · ${fmt(t.durationMs/1000)}",color=Design.muted)};Text("▶",Modifier.padding(12.dp),color=Design.primary)}} }
 }
}