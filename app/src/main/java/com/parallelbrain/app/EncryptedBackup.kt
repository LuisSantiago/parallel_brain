package com.parallelbrain.app

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object EncryptedBackup {
 private val magic="PBENC001".toByteArray(Charsets.US_ASCII)
 private const val rounds=600000
 private fun cipher(mode:Int,password:CharArray,salt:ByteArray,iv:ByteArray):Cipher {
  val spec=PBEKeySpec(password,salt,rounds,256)
  val raw=try{SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded}finally{spec.clearPassword()}
  return try{Cipher.getInstance("AES/GCM/NoPadding").apply{init(mode,SecretKeySpec(raw,"AES"),GCMParameterSpec(128,iv));updateAAD(magic)}}finally{raw.fill(0)}
 }
 fun seal(data:ByteArray,password:CharArray):ByteArray {
  val rng=SecureRandom();val salt=ByteArray(16).also{rng.nextBytes(it)};val iv=ByteArray(12).also{rng.nextBytes(it)}
  return magic+salt+iv+cipher(Cipher.ENCRYPT_MODE,password,salt,iv).doFinal(data)
 }
 fun open(data:ByteArray,password:CharArray):ByteArray {
  require(data.size>=52 && data.copyOfRange(0,8).contentEquals(magic))
  return cipher(Cipher.DECRYPT_MODE,password,data.copyOfRange(8,24),data.copyOfRange(24,36)).doFinal(data.copyOfRange(36,data.size))
 }
}
