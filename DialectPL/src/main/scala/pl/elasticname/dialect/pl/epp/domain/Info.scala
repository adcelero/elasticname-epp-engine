package pl.elasticname.dialect.pl.epp.domain

import java.net.IDN

import pl.elasticname.protocol.syntax.NameExtensions._
import pl.elasticname.protocol.Command
import play.api.libs.json.{JsValue, Json}

import scala.xml.{Elem, Node}

/**
  * Created by explorer on 07.11.2017.
  */
object Info {

  def write(cmd: Command):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1 epp-2.1.xsd">
      <command>
        <info>
          <domain:info xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1" xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/domain-2.1 domain-2.1.xsd">
            <domain:name hosts="all">{if (cmd.domain.name.isIDN) IDN.toASCII(cmd.domain.name) else cmd.domain.name}</domain:name>
            { if (cmd.domain.authinfo != null && !cmd.domain.authinfo.isEmpty)
            <domain:authInfo>
              <domain:pw>{cmd.domain.authinfo}</domain:pw>
            </domain:authInfo>

            }</domain:info>
        </info>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def read(infData:Node):JsValue = {

    Json.obj(
      "success" -> true,
      "domain" -> Json.toJson(
        infData.child.filter(node => node.label != "#PCDATA")
          .map(domainProperty =>

            if (domainProperty.label == "status") {
              Json.obj(domainProperty.label -> domainProperty.attribute("s").get.text)
            } else Json.obj(domainProperty.label -> domainProperty.text.trim)

          )
      )
    )
  }

}
