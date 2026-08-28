package pl.elasticname.dialect.pl.epp.host

import pl.elasticname.protocol.Command
import play.api.libs.json.{JsValue, Json}

import scala.xml.{Elem, Node}

object Create {

  def write(cmd: Command):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
 epp-2.1.xsd">
      <command>
        <create>
          <host:create
          xmlns:host="http://www.dns.pl/nask-epp-schema/host-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/host-2.1
       host-2.1.xsd">
            <host:name>{ cmd.host.name }</host:name>
            <host:addr ip="v4">{ cmd.host.address }</host:addr>
          </host:create>
        </create>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def read(creData: Node):JsValue = {
    Json.obj(
      "success" -> true,
      "host" -> (creData \ "name").text,
      "createDate" -> (creData \ "crDate").text.replace("T", " ").replace(".0Z", "")
    )
  }
}
