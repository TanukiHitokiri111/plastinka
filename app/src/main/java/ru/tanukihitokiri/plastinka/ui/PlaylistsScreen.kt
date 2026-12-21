package ru.tanukihitokiri.plastinka.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import ru.tanukihitokiri.plastinka.PlayerController
import ru.tanukihitokiri.plastinka.online.*
import ru.tanukihitokiri.plastinka.ui.theme.Design

@Composable fun PlaylistsScreen(controller: PlayerController) {
 val token=controller.settings.yandexToken
 var selected by remember(token){mutableStateOf<YandexPlaylist?>(null)}
 var playlists by remember(token){mutableStateOf<List<YandexPlaylist>>(emptyList())}
 var tracks by remember(token){mutableStateOf<List<OnlineTrack>>(emptyList())}
 var loading by remember(token){mutableStateOf(false)};var error by remember(token){mutableStateOf<String?>(null)}
 LaunchedEffect(token,selected){if(token.isNotBlank()){loading=true;error=null;try{val p=selected;if(p==null)playlists=withContext(Dispatchers.IO){YandexLibrary.playlists(token)} else {tracks=emptyList();tracks=withContext(Dispatchers.IO){YandexLibrary.playlistTracks(p.ownerUid,p.kind,token)}}}catch(e:CancellationException){throw e}catch(e:Exception){error=e.localizedMessage?:"Ошибка сети"}finally{loading=false}}}
 BackHandler(selected!=null){selected=null}
 Column(Modifier.fillMaxSize()) {
  if(token.isBlank()) Text("Укажите токен Яндекс.Музыки в настройках",Modifier.padding(vertical=18.dp),color=Design.muted)
  else {
   val p=selected
   if(p!=null){Text("‹ Назад",Modifier.clickable{selected=null}.padding(vertical=12.dp),color=Design.primary);Text(p.title,style=MaterialTheme.typography.headlineMedium,maxLines=2,overflow=TextOverflow.Ellipsis);Text("${p.trackCount} треков",color=Design.muted)}
   if(loading)CircularProgressIndicator(Modifier.padding(20.dp));error?.let{Text(it,Modifier.padding(vertical=12.dp),color=Design.muted)}
   if(!loading && error==null) {if(p==null) LazyColumn{items(playlists){item->Column(Modifier.fillMaxWidth().clickable{selected=item}.padding(vertical=12.dp)){Text(item.title,style=MaterialTheme.typography.bodyLarge);Text("${item.trackCount} треков · ${if(item.own)"свои" else "лайкнутые"}",color=Design.muted)}}} else OnlineTrackList(controller,tracks)}
  }
 }
}