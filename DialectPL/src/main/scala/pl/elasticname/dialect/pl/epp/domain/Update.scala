package pl.elasticname.dialect.pl.epp.domain

import pl.elasticname.protocol.Command

import scala.xml.Elem

/**
  * Created by explorer on 28.03.2018.
  */
object Update {

  def changeContact(cmd: Command): Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
     epp-2.1.xsd">
      <command>
        <update>
          <domain:update xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1" xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/domain-2.1 domain-2.1.xsd">
          <domain:name>{cmd.domain.name}</domain:name>
          <domain:chg>
            <domain:registrant>{cmd.domain.registrant}</domain:registrant>
          </domain:chg>
        </domain:update>
        </update>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def delegate(cmd: Command):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
     epp-2.1.xsd">
      <command>
        <update>
          <domain:update xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1" xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/domain-2.1 domain-2.1.xsd">
            <domain:name>{cmd.domain.name}</domain:name>

            {

            if (cmd.domain.ns1.isDefined && cmd.domain.ns2.isDefined) {

              <domain:add>
                <domain:ns>{cmd.domain.ns1.get}</domain:ns>
                <domain:ns>{cmd.domain.ns2.get}</domain:ns>
              </domain:add>

            }

            }


            {

            if (cmd.domain.oldNs1.isDefined && cmd.domain.oldNs2.isDefined) {

              <domain:rem>
                <domain:ns>{cmd.domain.oldNs1.get}</domain:ns>
                <domain:ns>{cmd.domain.oldNs2.get}</domain:ns>
              </domain:rem>

            }


            }
          </domain:update>

        </update>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }
}
