package ru.tanukihitokiri.plastinka.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import ru.tanukihitokiri.plastinka.PlayerController
import ru.tanukihitokiri.plastinka.audio.RouteKind
import ru.tanukihitokiri.plastinka.ui.theme.Design
import java.util.Locale
import kotlin.math.roundToInt

private fun frequency(hz:Int) = if(hz < 1000) "$hz" else if(hz % 1000 == 0) "${hz/1000}к" else String.format(Locale.US,"%.1fк",hz/1000f)
private val presets = linkedMapOf("Flat" to listOf(0f,0f,0f,0f,0f), "Bass Boost" to listOf(6f,4f,1f,0f,0f), "Rock" to listOf(5f,3f,-1f,3f,5f), "Pop" to listOf(-1f,2f,4f,2f,-1f), "Jazz" to listOf(4f,2f,0f,2f,4f), "Vocal" to listOf(-2f,0f,4f,3f,0f), "Electronic" to listOf(5f,3f,0f,2f,5f))

@Composable fun SoundScreen(controller:PlayerController, modifier:Modifier = Modifier) {
 val sound=controller.sound
 val revision=sound.revision
 val profile=sound.activeProfile
 val levels=profile.bandLevels
 val frequencies=remember(revision) { sound.bandFrequencies() }
 val count=frequencies.size
 val selected=presets.entries.firstOrNull { (_, v) -> (0 until count).all { i -> levels.getOrElse(i){0f} == v[if(count<=1) 0 else i*4/(count-1)] } }?.key
 val colors=SliderDefaults.colors(thumbColor=Design.primary,activeTrackColor=Design.primary,inactiveTrackColor=Design.highest)
 Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp)) {
  Row(Modifier.fillMaxWidth().padding(top=15.dp),verticalAlignment=Alignment.CenterVertically) {
   Column(Modifier.weight(1f)) { Text("Звук",style=MaterialTheme.typography.headlineMedium); Text("Выход: ${sound.output.portName}",color=Design.muted,style=MaterialTheme.typography.bodySmall) }
   Switch(checked=sound.document.enabled,onCheckedChange=sound::setEnabled)
  }
  Spacer(Modifier.height(18.dp))
  Column(Modifier.fillMaxWidth().border(1.dp,Design.outline,RoundedCornerShape(20.dp)).background(Design.surface,RoundedCornerShape(20.dp)).padding(16.dp)) {
   Text("Частотная характеристика",style=MaterialTheme.typography.titleMedium)
   Spacer(Modifier.height(12.dp))
   Row(verticalAlignment=Alignment.CenterVertically) {
    Column(Modifier.height(120.dp),verticalArrangement=Arrangement.SpaceBetween) { listOf("+12","0","−12").forEach{Text(it,color=Design.muted,style=MaterialTheme.typography.labelSmall)} }
    Spacer(Modifier.width(8.dp))
    Canvas(Modifier.weight(1f).height(120.dp)) {
     for(i in 0..4) { val y=size.height*i/4; drawLine(if(i==2) Design.muted.copy(alpha=.6f) else Design.outline,Offset(0f,y),Offset(size.width,y),strokeWidth=1.dp.toPx()) }
     val points=(0 until count).map { i -> Offset(if(count==1) size.width/2 else size.width*i/(count-1), size.height*(12f-levels.getOrElse(i){0f}.coerceIn(-12f,12f))/24f) }
     if(points.isNotEmpty()) {
      val curve=Path().apply { moveTo(points[0].x,points[0].y); for(i in 1 until points.size) { val a=points[i-1]; val b=points[i]; cubicTo((a.x+b.x)/2,a.y,(a.x+b.x)/2,b.y,b.x,b.y) } }
      val fill=Path().apply { addPath(curve); lineTo(points.last().x,size.height); lineTo(points.first().x,size.height); close() }
      drawPath(fill,Brush.verticalGradient(listOf(Design.primary.copy(alpha=.22f),Color.Transparent)))
      drawPath(curve,Brush.horizontalGradient(listOf(Design.primary,Design.secondary)),style=androidx.compose.ui.graphics.drawscope.Stroke(width=2.dp.toPx()))
      points.forEach { drawCircle(Design.primary,3.dp.toPx(),it) }
     }
    }
   }
   Row(Modifier.fillMaxWidth().padding(start=28.dp,top=6.dp),horizontalArrangement=Arrangement.SpaceBetween) { frequencies.forEach { Text(frequency(it),color=Design.muted,style=MaterialTheme.typography.labelSmall) } }
  }
  Spacer(Modifier.height(10.dp))
  (0 until count).forEach { i ->
   Row(Modifier.fillMaxWidth().height(40.dp),verticalAlignment=Alignment.CenterVertically) {
    Text(frequency(frequencies[i]),Modifier.width(44.dp),color=Design.muted,style=MaterialTheme.typography.labelSmall)
    Slider(value=levels.getOrElse(i){0f}.coerceIn(-12f,12f),onValueChange={ sound.setBandLevel(i,(it*2).roundToInt()/2f) },valueRange=-12f..12f,modifier=Modifier.weight(1f),colors=colors)
    Text(String.format(Locale.US,"%+.1f",levels.getOrElse(i){0f}),Modifier.width(45.dp).padding(start=8.dp),color=Design.text,style=MaterialTheme.typography.labelSmall)
   }
  }
  Spacer(Modifier.height(10.dp))
  Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) { presets.keys.forEach { name -> Text(name,Modifier.background(if(selected==name) Design.primary else Design.surface,RoundedCornerShape(50)).clickable { sound.applyPreset(name) }.padding(horizontal=15.dp,vertical=9.dp),color=if(selected==name) Design.onPrimary else Design.text,style=MaterialTheme.typography.labelMedium) } }
  Spacer(Modifier.height(26.dp)); Text("Эффекты",style=MaterialTheme.typography.titleLarge)
  Text("Усиление басов",Modifier.padding(top=10.dp),style=MaterialTheme.typography.bodyMedium)
  Slider(profile.bassBoost/1000f,sound::setBassBoost,colors=colors)
  Text("Виртуализация",style=MaterialTheme.typography.bodyMedium)
  Slider(profile.virtualizer/1000f,sound::setVirtualizer,colors=colors)
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) { Text("Тонкомпенсация",Modifier.weight(1f)); Switch(profile.loudness,sound::setLoudness) }
  Row(verticalAlignment=Alignment.CenterVertically) { TextButton(onClick=sound::setReferenceVolumeNow) { Text("Задать эталон") }; sound.document.binding(sound.output.key)?.referenceVolume?.let { Text("Эталон: ${(it*100).roundToInt()}%",color=Design.muted) } }
  Spacer(Modifier.height(20.dp)); Text("Профили",style=MaterialTheme.typography.titleLarge)
  sound.document.profiles.forEach { p ->
   Row(Modifier.fillMaxWidth().clickable { sound.selectProfile(p.id,false) }.padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { Text(p.name,color=if(profile.id==p.id) Design.primary else Design.text); Text(p.kind.name + if(profile.id==p.id && sound.isPinned) " · закреплён до отключения" else "",color=Design.muted,style=MaterialTheme.typography.bodySmall) }
    TextButton(onClick={sound.selectProfile(p.id,true)}) { Text("⇄ Закрепить") }
   }
  }
  Spacer(Modifier.height(20.dp)); Text("Выходы",style=MaterialTheme.typography.titleLarge)
  sound.document.bindings.forEach { b -> Text("${b.label} → ${sound.document.profile(b.profileId)?.name ?: b.profileId}",Modifier.padding(vertical=8.dp),color=Design.muted) }
  sound.pendingPrompt?.let { prompt -> Column(Modifier.fillMaxWidth().background(Design.primary.copy(alpha=.12f),RoundedCornerShape(16.dp)).padding(14.dp)) { Text("Это то же устройство: ${prompt.label}?"); Row { TextButton(onClick=sound::confirmSamePrompt){Text("Да")}; TextButton(onClick=sound::rejectSamePrompt){Text("Нет, новое")} } } }
  val isCar=sound.document.binding(sound.output.key)?.kind==RouteKind.CAR
  TextButton(onClick={sound.markCurrentCar(!isCar)}) { Text(if(isCar) "Это не машина" else "Это машина") }
  Spacer(Modifier.height(24.dp))
 }
}
