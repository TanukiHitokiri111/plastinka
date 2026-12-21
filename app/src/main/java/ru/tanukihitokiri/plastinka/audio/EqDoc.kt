package ru.tanukihitokiri.plastinka.audio

import android.media.AudioDeviceInfo
import org.json.JSONArray
import org.json.JSONObject

data class RouteKey(val portType:String,val uid:String)
enum class RouteKind { HEADPHONES,CAR,SPEAKER,OTHER }
data class RouteOutput(val portType:String,val portName:String,val uid:String) { val key get()=RouteKey(portType,uid); val kind get()=when(portType.toIntOrNull()){AudioDeviceInfo.TYPE_BUILTIN_SPEAKER->RouteKind.SPEAKER; AudioDeviceInfo.TYPE_WIRED_HEADSET,AudioDeviceInfo.TYPE_WIRED_HEADPHONES,AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,AudioDeviceInfo.TYPE_BLUETOOTH_SCO,AudioDeviceInfo.TYPE_BLE_HEADSET,AudioDeviceInfo.TYPE_USB_HEADSET,AudioDeviceInfo.TYPE_USB_DEVICE->RouteKind.HEADPHONES;else->RouteKind.OTHER} }
data class RouteBinding(var key:RouteKey,var label:String,var kind:RouteKind,var profileId:String,var modelHint:String?=null,var referenceVolume:Float?=null,var lastSeen:Long)
data class Pin(val key:RouteKey,val profileId:String)
data class EQProfile(val id:String,val name:String,val kind:RouteKind,val builtin:Boolean,val bandLevels:List<Float>,val bassBoost:Float=0f,val virtualizer:Float=0f,val loudness:Boolean=false,val preampDB:Double=0.0)
data class EQDocument(var enabled:Boolean=true,var profiles:MutableList<EQProfile> = mutableListOf(flat(),headphones(),car()),var bindings:MutableList<RouteBinding> = mutableListOf(),var pin:Pin?=null) {
 fun profile(id:String)=profiles.find{it.id==id}
 fun binding(k:RouteKey)=bindings.find{it.key==k}
 fun toJson():JSONObject {
  fun key(k:RouteKey)=JSONObject().put("portType",k.portType).put("uid",k.uid)
  val ps=JSONArray();profiles.forEach{ps.put(JSONObject().put("id",it.id).put("name",it.name).put("kind",it.kind.name).put("builtin",it.builtin).put("bandLevels",JSONArray(it.bandLevels)).put("bassBoost",it.bassBoost.toDouble()).put("virtualizer",it.virtualizer.toDouble()).put("loudness",it.loudness).put("preampDB",it.preampDB))}
  val bs=JSONArray();bindings.forEach{bs.put(JSONObject().put("key",key(it.key)).put("label",it.label).put("kind",it.kind.name).put("profileId",it.profileId).put("modelHint",it.modelHint).put("referenceVolume",it.referenceVolume?.toDouble()).put("lastSeen",it.lastSeen))}
  return JSONObject().put("enabled",enabled).put("profiles",ps).put("bindings",bs).put("pin",pin?.let{JSONObject().put("key",key(it.key)).put("profileId",it.profileId)})
 }
 companion object {
  fun flat()=EQProfile("flat","Без обработки",RouteKind.SPEAKER,true,List(5){0f});fun headphones()=EQProfile("headphones","Наушники",RouteKind.HEADPHONES,true,List(5){0f});fun car()=EQProfile("car","Машина",RouteKind.CAR,true,List(5){0f})
  fun fromJson(o:JSONObject):EQDocument {
   fun kind(s:String)=runCatching{RouteKind.valueOf(s)}.getOrDefault(RouteKind.OTHER)
   fun key(j:JSONObject?)=j?.let{RouteKey(it.optString("portType"),it.optString("uid"))}
   val doc=EQDocument(enabled=o.optBoolean("enabled",true));val arr=o.optJSONArray("profiles")
   if(arr!=null){val parsed=mutableListOf<EQProfile>();for(i in 0 until arr.length()){val p=arr.optJSONObject(i)?:continue;val id=p.optString("id");if(id.isBlank())continue;val a=p.optJSONArray("bandLevels");val levels=if(a==null)List(5){0f}else List(a.length()){a.optDouble(it,0.0).toFloat()};parsed.add(EQProfile(id,p.optString("name",id),kind(p.optString("kind")),p.optBoolean("builtin"),levels,p.optDouble("bassBoost",0.0).toFloat(),p.optDouble("virtualizer",0.0).toFloat(),p.optBoolean("loudness"),p.optDouble("preampDB",0.0)))};listOf(flat(),headphones(),car()).forEach{builtin->if(parsed.none{it.id==builtin.id})parsed.add(builtin)};doc.profiles=parsed}
   val bindings=o.optJSONArray("bindings");if(bindings!=null)for(i in 0 until bindings.length()){val b=bindings.optJSONObject(i)?:continue;val k=key(b.optJSONObject("key"))?:continue;doc.bindings.add(RouteBinding(k,b.optString("label"),kind(b.optString("kind")),b.optString("profileId","flat"),b.optString("modelHint").takeIf{it.isNotEmpty()},if(b.has("referenceVolume")&&!b.isNull("referenceVolume"))b.optDouble("referenceVolume",0.0).toFloat() else null,b.optLong("lastSeen")))}
   o.optJSONObject("pin")?.let{p->key(p.optJSONObject("key"))?.let{doc.pin=Pin(it,p.optString("profileId"))}}
   return doc
  }
 }
}