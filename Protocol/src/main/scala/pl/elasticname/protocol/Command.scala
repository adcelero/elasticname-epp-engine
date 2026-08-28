package pl.elasticname.protocol

import play.api.libs.json.JsValue
import pl.elasticname.protocol.syntax.JsExpressions._

object Command {


  def fromJson(cmdType:String, cmd: JsValue, user: User):Command = {

    new Command(
      cmdType,
      Login(
        userName = cmd > "user",
        password = cmd > "password"
      ),
      new Domain(
        authinfo = cmd \ "domain" ~ "authinfo",
        name = cmd \ "domain" > "name",
        registrant = cmd \ "domain" > "registrant",
        ns1 = cmd \ "domain" ~ "ns1",
        ns2 = cmd \ "domain" ~ "ns2",
        oldNs1 = cmd \ "domain" ~ "oldns1",
        oldNs2 = cmd \ "domain" ~ "oldns2",
        contactAdmin = cmd \ "domain" ~ "contactAdmin",
        contactTech = cmd \ "domain" ~ "contactTech",
        renewUnit = cmd \ "domain" ~ "renewUnit",
        renewPeriod = cmd \ "domain" ~ "renewPeriod"
      ),
      cmd,
      user,
      Paging(
        offset = cmd \ "paging" \ "offset" match {
          case offset if offset isDefined => offset.get.as[Int]
          case _ => 0
        },
        limit = cmd \ "paging" \ "limit" match {
          case limit if limit isDefined => limit.get.as[Int]
          case _ => 0
        }
      ),
      new Contact(
        idRegistry = cmd \ "contact" > "id",
        name = cmd \ "contact" > "name",
        organization = cmd \ "contact" ~ "organization",
        street = cmd \ "contact" ~ "street",
        postalInfo = cmd \ "contact" ~ "pc",
        city = cmd \ "contact" ~ "city",
        countryCode = cmd \ "contact" ~ "cc",
        phone = cmd \ "contact" ~ "phone",
        fax = cmd \ "contact" ~ "fax",
        email = cmd \ "contact" ~ "email"
      ),
      new Host(
        name = cmd \ "host" > "name",
        address = cmd \ "host" > "ip",
        oldAddress = cmd \ "host" ~ "oldip",
        status = None,
        clientID = None,
        dateCreated = None,
        updateClientID = None,
        dateUpdated = None,
        dateTransfered = None
      )
    )
  }

}

/**
  * Created by explorer on 08.11.2017.
  */
class Command(
               val name:String,
               val login: Login,
               var domain: Domain,
               val raw:JsValue,
               val user: User,
               var paging: Paging,
               var contact: Contact,
               var host: Host
             ) {

}

case class Login(userName:String, password: String)
case class Paging(var offset:Int, limit: Int)
