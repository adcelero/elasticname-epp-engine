package pl.elasticname.dialect.pl.epp.host

import pl.elasticname.protocol.Command

import scala.xml.Elem

object Update {

  def write(cmd:Command):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
 epp-2.1.xsd">
      <command>
        <update>
          <host:update
          xmlns:host="http://www.dns.pl/nask-epp-schema/host-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/host-2.1
       host-2.1.xsd">
            <host:name>{cmd.host.name}</host:name>
            <host:add>
              <host:addr ip="v4">{cmd.host.address}</host:addr>
            </host:add>

            { if (cmd.host.oldAddress.isDefined) <host:rem><host:addr ip="v4">{cmd.host.oldAddress.get}</host:addr></host:rem> }

          </host:update>
        </update>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }
}
