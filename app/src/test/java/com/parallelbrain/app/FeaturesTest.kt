package com.parallelbrain.app

import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class FeaturesTest {
 @Test fun encryptedBackupRoundTrip(){
  val plain="notas privadas".toByteArray();val password="una contraseña de prueba suficientemente larga".toCharArray()
  val a=EncryptedBackup.seal(plain,password);val b=EncryptedBackup.seal(plain,password)
  assertFalse(a.contentEquals(b));assertArrayEquals(plain,EncryptedBackup.open(a,password))
  try{EncryptedBackup.open(a,"contraseña incorrecta".toCharArray());fail("Accepted wrong password")}catch(expected:java.security.GeneralSecurityException){}
  a[a.lastIndex]=(a.last().toInt() xor 1).toByte()
  try{EncryptedBackup.open(a,password);fail("Accepted tampering")}catch(expected:java.security.GeneralSecurityException){}
 }
 @Test fun parsesSpanishDates(){
  val now=Calendar.getInstance().apply{clear();set(2026,Calendar.NOVEMBER,27,12,0)}.timeInMillis
  val result=QuickDates.parse("Comprar leche mañana a las 10",now)!!
  assertEquals("Comprar leche",result.title)
  val due=Calendar.getInstance().apply{timeInMillis=result.due}
  assertEquals(28,due.get(Calendar.DAY_OF_MONTH));assertEquals(10,due.get(Calendar.HOUR_OF_DAY));assertTrue(result.hasTime)
  assertEquals(now+30*60_000L,QuickDates.parse("Sacar la basura dentro de 30 minutos",now)!!.due)
  assertNull(QuickDates.parse("Comprar leche mañana a las 45",now))
 }
}
