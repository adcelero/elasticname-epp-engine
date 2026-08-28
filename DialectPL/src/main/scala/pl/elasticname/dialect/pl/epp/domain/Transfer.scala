package pl.elasticname.dialect.pl.epp.domain

import java.net.IDN
import pl.elasticname.protocol.syntax.NameExtensions._
import pl.elasticname.protocol.Command
import play.api.libs.json.{JsValue, Json}

import scala.xml.{Elem, Node}

/**
  * EPP XML generator and parser for Domain Transfer operation (NASK EPP 2.1)
  */
object Transfer {

  def write(cmd: Command): Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
     epp-2.1.xsd">
      <command>
        <transfer op="request">
          <domain:transfer
          xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/domain-2.1
       domain-2.1.xsd">
            <domain:name>{if (cmd.domain.name.isIDN) IDN.toASCII(cmd.domain.name) else cmd.domain.name}</domain:name>
            <domain:authInfo>
              <domain:pw>{cmd.domain.authinfo.getOrElse("")}</domain:pw>
            </domain:authInfo>
          </domain:transfer>
        </transfer>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def read(trnData: Node): JsValue = {
    Json.obj(
      "success" -> true,
      "name" -> (trnData \ "name").text,
      "trStatus" -> (trnData \ "trStatus").text,
      "reID" -> (trnData \ "reID").text,
      "reDate" -> (trnData \ "reDate").text,
      "acID" -> (trnData \ "acID").text,
      "acDate" -> (trnData \ "acDate").text,
      "exDate" -> (trnData \ "exDate").text
    )
  }
}
