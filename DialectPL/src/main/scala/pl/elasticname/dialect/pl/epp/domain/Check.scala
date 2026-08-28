package pl.elasticname.dialect.pl.epp.domain

import java.net.IDN

import pl.elasticname.protocol.syntax.NameExtensions._
import pl.elasticname.protocol.Command
import play.api.libs.json.{JsBoolean, JsValue, Json}

import scala.xml.{Elem, NodeSeq}

/**
  * Created by explorer on 14.11.2017.
  */
object Check {

  def write(cmd: Command): Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1 epp-2.1.xsd">
      <command>
        <check>
          <domain:check xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1" xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/domain-2.1 domain-2.1.xsd">
            <domain:name>{if (cmd.domain.name.isIDN) IDN.toASCII(cmd.domain.name) else cmd.domain.name}</domain:name>
          </domain:check>
        </check>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def read(chkData:NodeSeq):JsValue = {
    val availAttr = (chkData \ "cd" \ "name" \ "@avail").text.trim
    val available = availAttr == "true" || availAttr == "1"
    val availableToReserve = availAttr == "true" || availAttr == "1"

    Json.obj(
      "success" -> true,
      "domain" -> (chkData \ "cd" \ "name").text.trim,
      "available" -> available,
      "available_reserve" -> availableToReserve
    )
  }
}
