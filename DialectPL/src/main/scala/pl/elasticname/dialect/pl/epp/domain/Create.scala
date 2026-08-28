package pl.elasticname.dialect.pl.epp.domain

import java.net.IDN

import pl.elasticname.protocol.syntax.NameExtensions._
import pl.elasticname.protocol.Command
import play.api.libs.json.{JsValue, Json}

import scala.xml.{Elem, Node}

/**
  * Created by explorer on 11.03.2018.
  */
object Create {

  def write(cmd: Command):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
     epp-2.1.xsd">
      <command>
        <create>
          <domain:create
          xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/domain-2.1 domain-2.1.xsd">
            <domain:name>{if (cmd.domain.name.isIDN) IDN.toASCII(cmd.domain.name) else cmd.domain.name}</domain:name>
            <domain:period unit="y">1</domain:period>
            <domain:ns>{cmd.domain.ns1.getOrElse("")}</domain:ns>
            <domain:ns>{cmd.domain.ns2.getOrElse("")}</domain:ns>
            <domain:registrant>{cmd.domain.registrant}</domain:registrant>
            { if (cmd.domain.contactAdmin.isDefined) <domain:contact type="admin">{cmd.domain.contactAdmin.get}</domain:contact> }
            { if (cmd.domain.contactTech.isDefined) <domain:contact type="tech">{cmd.domain.contactTech.get}</domain:contact> }
            <domain:authInfo>
              <domain:pw>{cmd.domain.authinfo.getOrElse(cmd.domain.generateAuthinfo())}</domain:pw>
            </domain:authInfo>
          </domain:create>
        </create>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def book(cmd:Command):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1 epp-2.1.xsd">
      <command>
        <create>
          <domain:create
          xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/domain-2.1 domain-2.1.xsd">
            <domain:name>{cmd.domain.name}</domain:name>
            <domain:period unit="y">1</domain:period>
            <domain:ns>{cmd.domain.ns1.getOrElse("")}</domain:ns>
            <domain:ns>{cmd.domain.ns2.getOrElse("")}</domain:ns>
            <domain:registrant>{cmd.domain.registrant}</domain:registrant>
            { if (cmd.domain.contactAdmin.isDefined) <domain:contact type="admin">{cmd.domain.contactAdmin.get}</domain:contact> }
            { if (cmd.domain.contactTech.isDefined) <domain:contact type="tech">{cmd.domain.contactTech.get}</domain:contact> }
            <domain:authInfo>
              <domain:pw>{cmd.domain.authinfo.getOrElse(cmd.domain.generateAuthinfo())}</domain:pw>
            </domain:authInfo>
          </domain:create>
        </create>
        <extension>
          <extdom:create
          xmlns:extdom="http://www.dns.pl/nask-epp-schema/extdom-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/extdom-2.1 extdom-2.1.xsd">
            <extdom:book/>
          </extdom:create>
        </extension>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def read(creData: Node):JsValue = {
    Json.obj(
      "success" -> true,
      "createDate" -> (creData \ "crDate").text,
      "expireDate" -> (creData \ "exDate").text
    )
  }

}
