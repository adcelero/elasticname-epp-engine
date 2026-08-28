package pl.elasticname.dialect.pl.epp.report

import pl.elasticname.protocol.Command

import scala.xml.Elem

/**
  * Created by explorer on 07.04.2018.
  */
object Get {

  def id(cmd:Command):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
     epp-2.1.xsd">
      <extension>
        <extreport:report
        xmlns:extreport="http://www.dns.pl/nask-epp-schema/extreport-2.1"
        xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/extreport-2.1
     extreport-2.1.xsd">
          <extreport:getData>
            <extreport:extreportId>{cmd.domain.name}</extreport:extreportId>
          </extreport:getData>
        </extreport:report>
      </extension>
    </epp>
  }
}
