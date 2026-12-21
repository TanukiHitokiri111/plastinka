package ru.tanukihitokiri.plastinka.audio

import android.content.Context
import android.database.ContentObserver
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings

class RouteMonitor(context:Context, private val onRoute:(RouteOutput)->Unit, private val onVolume:(Float)->Unit):AutoCloseable {
 private val ctx=context.applicationContext
 private val manager=ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
 private val handler=Handler(Looper.getMainLooper())
 private val callback=object:AudioDeviceCallback(){override fun onAudioDevicesAdded(addedDevices:Array<out AudioDeviceInfo>){refresh()};override fun onAudioDevicesRemoved(removedDevices:Array<out AudioDeviceInfo>){refresh()}}
 private val observer=object:ContentObserver(handler){override fun onChange(selfChange:Boolean){volume()}}
 init { manager.registerAudioDeviceCallback(callback,handler);ctx.contentResolver.registerContentObserver(Settings.System.CONTENT_URI,true,observer);refresh();volume() }
 private fun volume(){val max=manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);onVolume(if(max>0)manager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()/max else 0f)}
 private fun refresh(){val d=manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).maxByOrNull { when(it.type){AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,AudioDeviceInfo.TYPE_BLE_HEADSET->4;AudioDeviceInfo.TYPE_USB_HEADSET,AudioDeviceInfo.TYPE_USB_DEVICE->3;AudioDeviceInfo.TYPE_WIRED_HEADSET,AudioDeviceInfo.TYPE_WIRED_HEADPHONES->2;AudioDeviceInfo.TYPE_BUILTIN_SPEAKER->1;else->0} };if(d!=null)onRoute(RouteOutput(d.type.toString(),d.productName.toString(),d.address.takeIf{it.isNotBlank()}?:"id:${d.id}")) }
 override fun close(){manager.unregisterAudioDeviceCallback(callback);ctx.contentResolver.unregisterContentObserver(observer)}
}