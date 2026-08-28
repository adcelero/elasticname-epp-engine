package pl.elasticname.dialect.pl.epp.contact

import java.text.SimpleDateFormat

import pl.elasticname.protocol.Command
import play.api.libs.json.{JsValue, Json}

import scala.xml.{Elem, Node}

/**
  * Created by explorer on 19.02.2018.
  */
object Create {

  def write(cmd: Command):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
     epp-2.1.xsd">
      <command>
        <create>
          <contact:create
          xmlns:contact="http://www.dns.pl/nask-epp-schema/contact-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/contact-2.1
       contact-2.1.xsd">
            <contact:id>{cmd.contact.idRegistry}</contact:id>
            <contact:postalInfo type="loc">
              <contact:name>{cmd.contact.name}</contact:name>

              {if (cmd.contact.organization.isDefined && cmd.contact.organization.get.nonEmpty)
                <contact:org>{cmd.contact.organization.get.trim}</contact:org>
              }

              <contact:addr>
                <contact:street>{cmd.contact.street.getOrElse("")}</contact:street>
                <contact:city>{cmd.contact.city.getOrElse("")}</contact:city>
                <contact:pc>{cmd.contact.postalInfo.getOrElse("")}</contact:pc>
                <contact:cc>{cmd.contact.countryCode.getOrElse("PL")}</contact:cc>
              </contact:addr>
            </contact:postalInfo>

            {if (cmd.contact.phone.isDefined && cmd.contact.phone.get.nonEmpty)
              <contact:voice>{cmd.contact.phone.get}</contact:voice>
            }

            {if (cmd.contact.fax.isDefined && cmd.contact.fax.get.nonEmpty)
              <contact:fax>{cmd.contact.fax.get}</contact:fax>
            }

            <contact:email>{cmd.contact.email.getOrElse("")}</contact:email>
            <contact:authInfo>
              <contact:pw>{cmd.contact.authinfo}</contact:pw>
            </contact:authInfo>
          </contact:create>
        </create>
        <extension>
          <extcon:create
          xmlns:extcon="http://www.dns.pl/nask-epp-schema/extcon-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/extcon-2.1
        extcon-2.1.xsd">
            <extcon:individual>{if (cmd.contact.organization.isDefined) 1 else 0}</extcon:individual>
          </extcon:create>
        </extension>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def read(creData: Node):JsValue = {
    Json.obj(
      "success" -> true,
      "registrant" -> (creData \ "id").text,
      "createDate" -> (creData \ "crDate").text.replace("T", " ").replace(".0Z", "")
    )
  }
}
