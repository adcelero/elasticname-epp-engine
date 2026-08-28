package pl.elasticname.dialect.pl.epp.report

import pl.elasticname.protocol.Command

import scala.xml.Elem

/**
  * Created by explorer on 29.03.2018.
  */
object Domains {

  def write(cmd: Command):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
     epp-2.1.xsd">
      <extension>
        <extreport:report
        xmlns:extreport="http://www.dns.pl/nask-epp-schema/extreport-2.0"
        xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/extreport-2.0
    extreport-2.0.xsd">
          <extreport:domain>
            <extreport:state>STATE_REGISTERED</extreport:state>
          </extreport:domain>
          <extreport:offset>{cmd.paging.offset}</extreport:offset>
          <extreport:limit>{cmd.paging.limit}</extreport:limit>
        </extreport:report>
      </extension>
    </epp>
  }
}
