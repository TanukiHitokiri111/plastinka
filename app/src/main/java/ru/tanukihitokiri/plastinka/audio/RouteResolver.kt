package ru.tanukihitokiri.plastinka.audio

data class RoutePrompt(val label:String,val newKey:RouteKey,val oldKey:RouteKey?=null)
data class Decision(val profileId:String,val rule:Int,val doc:EQDocument,val prompt:RoutePrompt?=null)
object RouteResolver {
 fun fallback(k:RouteKind)=when(k){RouteKind.HEADPHONES->"headphones";RouteKind.CAR->"car";else->"flat"}
 fun resolve(o:RouteOutput,input:EQDocument,now:Long):Decision { val d=input; val p=d.pin
  if(p!=null){if(p.key==o.key&&d.profile(p.profileId)!=null)return Decision(p.profileId,1,d);d.pin=null}
  d.binding(o.key)?.let{it.label=o.portName;it.lastSeen=now;return Decision(d.profile(it.profileId)?.id?:fallback(it.kind),2,d)}
  if(o.kind==RouteKind.CAR){d.bindings.add(RouteBinding(o.key,o.portName,o.kind,"car",lastSeen=now));return Decision("car",3,d)}
  d.bindings.find{it.key.portType==o.key.portType&&it.label==o.portName}?.let{return Decision(it.profileId,4,d,RoutePrompt(o.portName,o.key,it.key))}
  if(o.kind==RouteKind.HEADPHONES){d.bindings.add(RouteBinding(o.key,o.portName,o.kind,"headphones",lastSeen=now));return Decision("headphones",5,d,RoutePrompt(o.portName,o.key))}
  return Decision("flat",if(o.kind==RouteKind.SPEAKER)6 else 7,d)
 }
 fun confirmSameDevice(n:RouteKey,old:RouteKey,d:EQDocument){d.binding(old)?.key=n}
 fun rejectSameDevice(o:RouteOutput,d:EQDocument,now:Long){d.bindings.add(RouteBinding(o.key,o.portName,RouteKind.HEADPHONES,"headphones",lastSeen=now))}
 fun markCar(k:RouteKey,car:Boolean,d:EQDocument){d.binding(k)?.apply{kind=if(car)RouteKind.CAR else RouteKind.HEADPHONES;profileId=if(car)"car" else "headphones"}}
 fun pin(id:String,o:RouteOutput,d:EQDocument){d.pin=Pin(o.key,id)}
 fun bind(id:String,o:RouteOutput,d:EQDocument,now:Long){d.pin=null;d.binding(o.key)?.apply{profileId=id;lastSeen=now}?:d.bindings.add(RouteBinding(o.key,o.portName,o.kind,id,lastSeen=now))}
 fun deleteProfile(id:String,d:EQDocument){if(d.profile(id)?.builtin==true)return;d.profiles.removeAll{it.id==id};d.bindings.forEach{if(it.profileId==id)it.profileId=fallback(it.kind)};if(d.pin?.profileId==id)d.pin=null}
}