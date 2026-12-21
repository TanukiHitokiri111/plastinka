package ru.tanukihitokiri.plastinka.audio

import android.content.Context
import android.media.audiofx.*
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlin.math.pow

class SoundController(context:Context, private val onGain:(Float)->Unit={}):AutoCloseable {
 private val file=context.filesDir.resolve("equalizer.json")
 var document=try{EQDocument.fromJson(org.json.JSONObject(file.readText()))}catch(e:Exception){EQDocument()};private set
 var output=RouteOutput("2","Speaker","speaker");private set
 var volume=1f;private set
 var activeProfile=document.profile("flat")!!;private set
 val isPinned get()=document.pin?.key==output.key
 var pendingPrompt:RoutePrompt?=null;private set
 private var equalizer:Equalizer?=null;private var bass:BassBoost?=null;private var virtualizer:Virtualizer?=null;private var loud:LoudnessEnhancer?=null;private var session=-1
 var revision by androidx.compose.runtime.mutableIntStateOf(0); private set
 private val monitor=RouteMonitor(context,{onRouteChanged(it)},{volume=it;apply()})
 private fun safely(block:()->Unit){try{block()}catch(e:Exception){Log.w("SoundController","Audio effect unavailable",e)}}
 private fun save(){revision++; safely{file.writeText(document.toJson().toString())}}
 fun bandFrequencies():List<Int> = try { equalizer?.let { eq -> List(eq.numberOfBands.toInt()) { eq.getCenterFreq(it.toShort()) / 1000 } } ?: listOf(60,230,910,3600,14000) } catch(e:Exception) { listOf(60,230,910,3600,14000) }
 fun confirmSamePrompt(){ val p=pendingPrompt?:return; p.oldKey?.let{RouteResolver.confirmSameDevice(p.newKey,it,document)}; pendingPrompt=null; apply(); save() }
 fun rejectSamePrompt(){ val p=pendingPrompt?:return; if(p.oldKey!=null && document.binding(output.key)==null) RouteResolver.rejectSameDevice(output,document,System.currentTimeMillis()); pendingPrompt=null; activeProfile=document.profile(document.binding(output.key)?.profileId?:"headphones")?:activeProfile; apply(); save() }
 fun markCurrentCar(car:Boolean){ if(document.binding(output.key)==null) RouteResolver.bind(activeProfile.id,output,document,System.currentTimeMillis()); RouteResolver.markCar(output.key,car,document); activeProfile=document.binding(output.key)?.profileId?.let { document.profile(it) }?:activeProfile; apply(); save() }
 fun attach(id:Int){if(id==session)return;releaseEffects();session=id;if(id<=0)return;safely{equalizer=Equalizer(1000,id)};safely{bass=BassBoost(1000,id)};safely{virtualizer=Virtualizer(1000,id)};safely{loud=LoudnessEnhancer(id)};apply();revision++}
 fun apply(){val p=activeProfile; safely{equalizer?.let{eq->eq.enabled=document.enabled;if(document.enabled){val range=eq.bandLevelRange;val gain=if(p.loudness)document.binding(output.key)?.referenceVolume?.let{(48*(it-volume)).coerceIn(0f,24f)*0.52f}?:0f else 0f;for(i in 0 until eq.numberOfBands.toInt()){val v=(p.bandLevels.getOrElse(i){0f}+if(i==0)gain else 0f)*100;eq.setBandLevel(i.toShort(),v.toInt().coerceIn(range[0].toInt(),range[1].toInt()).toShort())}}}};safely{bass?.apply{enabled=document.enabled;setStrength(p.bassBoost.toInt().coerceIn(0,1000).toShort())}};safely{virtualizer?.apply{enabled=document.enabled;setStrength(p.virtualizer.toInt().coerceIn(0,1000).toShort())}};safely{loud?.enabled=false};onGain(volumeFactor())}
 fun volumeFactor():Float=if(!document.enabled)1f else 10.0.pow(-((activeProfile.bandLevels.maxOrNull()?:0f).coerceAtLeast(0f))/20.0).toFloat()
 fun onRouteChanged(o:RouteOutput){output=o;val decision=RouteResolver.resolve(o,document,System.currentTimeMillis());document=decision.doc;pendingPrompt=decision.prompt;activeProfile=document.profile(decision.profileId)?:document.profile("flat")!!;apply();save()}
 fun selectProfile(id:String,onlyUntilDisconnect:Boolean){val p=document.profile(id)?:return;if(onlyUntilDisconnect)RouteResolver.pin(id,output,document) else RouteResolver.bind(id,output,document,System.currentTimeMillis());activeProfile=p;apply();save()}
 private fun update(p:EQProfile){val i=document.profiles.indexOfFirst{it.id==p.id};if(i>=0)document.profiles[i]=p;activeProfile=p;apply();save()}
 fun setBandLevel(i:Int,db:Float){if(i<0)return;val b=activeProfile.bandLevels.toMutableList();while(b.size<=i)b.add(0f);b[i]=db;update(activeProfile.copy(bandLevels=b,preampDB=-(b.maxOrNull()?:0f).coerceAtLeast(0f).toDouble()))}
 fun setBassBoost(v:Float)=update(activeProfile.copy(bassBoost=v.coerceIn(0f,1f)*1000))
 fun setVirtualizer(v:Float)=update(activeProfile.copy(virtualizer=v.coerceIn(0f,1f)*1000))
 fun setLoudness(on:Boolean)=update(activeProfile.copy(loudness=on))
 fun setReferenceVolumeNow(){if(document.binding(output.key)==null) RouteResolver.bind(activeProfile.id,output,document,System.currentTimeMillis()); document.binding(output.key)?.referenceVolume=volume;apply();save()}
 fun setEnabled(on:Boolean){document.enabled=on;apply();save()}
 fun applyPreset(name:String){val b=when(name){"Bass Boost"->listOf(6f,4f,1f,0f,0f);"Rock"->listOf(5f,3f,-1f,3f,5f);"Pop"->listOf(-1f,2f,4f,2f,-1f);"Jazz"->listOf(4f,2f,0f,2f,4f);"Vocal"->listOf(-2f,0f,4f,3f,0f);"Electronic"->listOf(5f,3f,0f,2f,5f);else->List(5){0f}};val n=equalizer?.numberOfBands?.toInt()?:5;val levels=List(n){b[if(n<=1)0 else it*4/(n-1)]};update(activeProfile.copy(bandLevels=levels,preampDB=-(levels.maxOrNull()?:0f).coerceAtLeast(0f).toDouble()))}
 private fun releaseEffects(){safely{equalizer?.release()};safely{bass?.release()};safely{virtualizer?.release()};safely{loud?.release()};equalizer=null;bass=null;virtualizer=null;loud=null}
 override fun close(){monitor.close();releaseEffects()}
}