package pl.elasticname.protocol

import java.util.Base64

import pl.elasticname.protocol.helpers.Hash

import scala.util.Random

/**
  * Created by explorer on 08.11.2017.
  */
class RegistryParams(val clientId:String, var password:String, val changePasswordAtLogin:Boolean,
                     val url: String, val contactPrefix:String,
                     val defaultDns:List[String], val defaultDnsIp:List[String]) {

  def newPassword():String = Hash(30)

}