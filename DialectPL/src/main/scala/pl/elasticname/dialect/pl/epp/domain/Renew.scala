package pl.elasticname.dialect.pl.epp.domain

import java.net.IDN
import java.text.SimpleDateFormat

import pl.elasticname.protocol.syntax.NameExtensions._
import pl.elasticname.protocol.Command
import play.api.libs.json.{JsValue, Json}

import scala.xml.{Elem, Node}

/**
  * Created by explorer on 25.02.2018.
  */
object Renew {

  private val dates = new SimpleDateFormat("yyyy-MM-dd")

  def autoRenewDisable(cmd: Command):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
     epp-2.1.xsd">
      <command>
        <update>
          <domain:update
          xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/domain-2.1
       domain-2.1.xsd">
            <domain:name>{if (cmd.domain.name.isIDN) IDN.toASCII(cmd.domain.name) else cmd.domain.name}</domain:name>
            <domain:add>
              <domain:status s="clientRenewProhibited"/>
            </domain:add>
          </domain:update>
        </update>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def write(cmd: Command):Elem = {

    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
     epp-2.1.xsd">
      <command>
        <renew>
          <domain:renew
          xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/domain-2.1
       domain-2.1.xsd">
            <domain:name>{if (cmd.domain.name.isIDN) IDN.toASCII(cmd.domain.name) else cmd.domain.name}</domain:name>
            <domain:curExpDate>{dates.format(cmd.domain.dateExpire.get)}</domain:curExpDate>
            <domain:period unit="y">1</domain:period>
          </domain:renew>
        </renew>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def writeWithReactivate(cmd: Command):Elem = {

    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
     epp-2.1.xsd">
      <command>
        <renew>
          <domain:renew
          xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/domain-2.1
       domain-2.1.xsd">
            <domain:name>{if (cmd.domain.name.isIDN) IDN.toASCII(cmd.domain.name) else cmd.domain.name}</domain:name>
            <domain:curExpDate>{dates.format(cmd.domain.dateExpire.get)}</domain:curExpDate>
            <domain:period unit="y">1</domain:period>
          </domain:renew>
        </renew>
        <extension>
          <extdom:renew
          xmlns:extdom="http://www.dns.pl/nask-epp-schema/extdom-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/extdom-2.1
    extdom-2.1.xsd">
            <extdom:reactivate/>
          </extdom:renew>
        </extension>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def read(renData:Node):JsValue = {
    Json.obj("success" -> true, "expireDate" -> (renData \ "exDate").text, "name" -> (renData \ "name").text)
  }
}
