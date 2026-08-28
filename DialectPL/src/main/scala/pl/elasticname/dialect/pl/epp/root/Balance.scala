package pl.elasticname.dialect.pl.epp.root

import pl.elasticname.protocol.Command
import play.api.libs.json.{JsValue, Json}

import scala.xml.{Elem, Node}

/**
  * Created by explorer on 12.12.2018.
  */
object Balance {

  def apply(cmd: Command): Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
     epp-2.1.xsd">
      <extension>
        <extreport:report
        xmlns:extreport="http://www.dns.pl/nask-epp-schema/extreport-2.1"
        xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/extreport-2.1
     extreport-2.1.xsd">
          <extreport:prepaid>
            <extreport:paymentFunds>
              <extreport:accountType>DOMAIN</extreport:accountType>
            </extreport:paymentFunds>
          </extreport:prepaid>
        </extreport:report>
      </extension>
    </epp>
  }

  def read(response: Node):JsValue = {
    Json.obj(
      "success" -> true,
      "balance" -> Math.round((response \\ "paymentFundsData" \ "currentBalance").text.toFloat * 100) / 100.0
    )
  }
}
