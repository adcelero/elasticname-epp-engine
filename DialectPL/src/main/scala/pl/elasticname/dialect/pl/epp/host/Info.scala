package pl.elasticname.dialect.pl.epp.host

import pl.elasticname.protocol.Command

import scala.xml.Elem

object Info {

  def write(cmd:Command):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
epp-2.1.xsd">
      <command>
        <info>
          <host:info
          xmlns:host="http://www.dns.pl/nask-epp-schema/host-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/host-2.1
      host-2.1.xsd">
            <host:name>{cmd.host.name}</host:name>
          </host:info>
        </info>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

}
