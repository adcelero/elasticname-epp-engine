package pl.elasticname.protocol

import java.sql.Timestamp
import java.util.{Base64, Date}

import pl.elasticname.protocol.helpers.Hash



/**
  * Created by explorer on 08.11.2017.
  */
class Domain(var authinfo:Option[String] = None, val name: String, var registrant: String = "",
             var ns1:Option[String] = None,
             var ns2:Option[String] = None,
             var oldNs1:Option[String] = None,
             var oldNs2:Option[String] = None,
             var clientID:Option[String] = None,
             var dateCreated:Option[Timestamp] = None,
             var dateExpire:Option[Timestamp] = None,
             var updateClientID:Option[String] = None,
             var dateUpdated:Option[Timestamp] = None,
             var dateTransfered:Option[Timestamp] = None,
             var book:Option[Boolean] = None,
             var contactAdmin:Option[String] = None,
             var contactTech:Option[String] = None,
             var renewUnit:Option[String] = Some("y"),
             var renewPeriod:Option[String] = Some("1")
            ) {

  private val regexTld = """\.([a-z0-9]+)$""".r.unanchored

  val domainTld:String = {
    name match {
      case regexTld(tld) => tld
      case _ => ""
    }
  }

  val domainKind:String = name match {
    case name if name.nonEmpty && name.contains(".") => name.substring(name.indexOf("."))
    case _ => ""
  }

  def setBook(value:Boolean):Unit = book = Some(value)

  def generateAuthinfo():String = Hash(16)
}