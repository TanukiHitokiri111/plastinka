package ru.tanukihitokiri.plastinka.audio

import org.junit.Assert.*
import org.junit.Test

class RouteResolverTest {
 private fun hp(uid:String="a")=RouteOutput("3","Headphones",uid)
 private fun resolve(o:RouteOutput,d:EQDocument=EQDocument())=RouteResolver.resolve(o,d,123)
 @Test fun newHeadphones(){val r=resolve(hp());assertEquals(5,r.rule);assertNotNull(r.prompt);assertEquals("headphones",r.profileId)}
 @Test fun speaker(){assertEquals(6,resolve(RouteOutput("2","speaker","x")).rule)}
 @Test fun other(){assertEquals(7,resolve(RouteOutput("9","other","x")).rule)}
 @Test fun pinWins(){val d=EQDocument();RouteResolver.pin("car",hp(),d);assertEquals(1,resolve(hp(),d).rule)}
 @Test fun pinClearsOnChange(){val d=EQDocument();RouteResolver.pin("car",hp(),d);resolve(hp("b"),d);assertNull(d.pin)}
 @Test fun bindingUpdates(){val d=EQDocument();RouteResolver.bind("car",hp(),d,1);val r=resolve(hp().copy(portName="new"),d);assertEquals(2,r.rule);assertEquals("car",r.profileId);assertEquals(123,d.bindings[0].lastSeen)}
 @Test fun sameDeviceConfirm(){val d=EQDocument();resolve(hp(),d);val r=resolve(hp("b"),d);assertEquals(4,r.rule);RouteResolver.confirmSameDevice(hp("b").key,hp().key,d);assertNotNull(d.binding(hp("b").key))}
 @Test fun sameDeviceReject(){val d=EQDocument();resolve(hp(),d);RouteResolver.rejectSameDevice(hp("b"),d,2);assertEquals(2,d.bindings.size)}
 @Test fun deleteMovesBinding(){val d=EQDocument();d.profiles.add(EQProfile("custom","custom",RouteKind.HEADPHONES,false,listOf(1f)));RouteResolver.bind("custom",hp(),d,1);RouteResolver.pin("custom",hp(),d);RouteResolver.deleteProfile("custom",d);assertEquals("headphones",d.binding(hp().key)?.profileId);assertNull(d.pin)}
 @Test fun markCar(){val d=EQDocument();resolve(hp(),d);RouteResolver.markCar(hp().key,true,d);assertEquals("car",resolve(hp(),d).profileId)}
}