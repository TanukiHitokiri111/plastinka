package ru.tanukihitokiri.plastinka.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import ru.tanukihitokiri.plastinka.CoverArt
import ru.tanukihitokiri.plastinka.PlayerController
import ru.tanukihitokiri.plastinka.ui.theme.Design

@Composable fun QueueScreen(controller: PlayerController, onClose: () -> Unit) {
    BackHandler(onBack=onClose)
    Column(Modifier.fillMaxSize().background(Design.background).padding(horizontal=16.dp)) {
        Row(Modifier.fillMaxWidth().height(72.dp), verticalAlignment=Alignment.CenterVertically) {
            Text("‹", Modifier.clickable(onClick=onClose).padding(end=20.dp), fontSize=32.sp)
            Column { Text("Очередь", style=MaterialTheme.typography.headlineMedium); Text("${controller.queue.size} треков", color=Design.muted, style=MaterialTheme.typography.bodySmall) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween) {
            TextButton(onClick=controller::shuffleQueue) { Text("⤨  Перемешать") }
            TextButton(onClick=controller::clearQueue) { Text("Очистить") }
        }
        LazyColumn(contentPadding=PaddingValues(bottom=20.dp)) {
            itemsIndexed(controller.queue) { index, track ->
                val active = index == controller.currentIndex
                Row(Modifier.fillMaxWidth().background(if(active) Design.active else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(Design.activeRow)).clickable { controller.skipTo(index) }.padding(8.dp), verticalAlignment=Alignment.CenterVertically) {
                    CoverArt(track, Modifier.size(48.dp), Design.listCover, TextUnit.Unspecified)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(track.title, color=if(active) Design.primary else Design.text, maxLines=1, overflow=TextOverflow.Ellipsis, style=MaterialTheme.typography.bodyLarge)
                        val seconds=track.durationMs.coerceAtLeast(0)/1000
                        Text("${track.artist} · ${seconds/60}:${(seconds%60).toString().padStart(2,'0')}", color=Design.muted, maxLines=1, overflow=TextOverflow.Ellipsis, style=MaterialTheme.typography.bodySmall)
                    }
                    if(active) Text("▂▆▃▅", color=Design.primary, style=MaterialTheme.typography.labelSmall)
                    Text("✕", Modifier.clickable { controller.removeFromQueue(index) }.padding(12.dp), color=Design.muted)
                }
            }
        }
    }
}
