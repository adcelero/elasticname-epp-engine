package pl.elasticname.protocol.helpers

import java.security.MessageDigest

import scala.util.Random

object Hash {

  def apply(length: Int):String = {
    val random = new Random()
    val chars = for (nr <- 1 to length / 2) yield Integer.toHexString(random.nextInt(255))
    chars.mkString
  }

  def md5(text:String):String = hash("MD5", text)

  def hash(algorithm:String, text: String):String = MessageDigest.getInstance(algorithm).digest(text.getBytes)
    .map("%02X" format _).mkString.toLowerCase

}
