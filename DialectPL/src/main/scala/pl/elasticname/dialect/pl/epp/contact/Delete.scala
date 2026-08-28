package pl.elasticname.dialect.pl.epp.contact

import pl.elasticname.protocol.Command

import scala.xml.Elem

/**
  * Created by explorer on 24.05.2018.
  */

object Delete {

  def write(cmd:Command):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1 epp-2.1.xsd">
      <command>
        <delete>
          <contact:delete
          xmlns:contact="http://www.dns.pl/nask-epp-schema/contact-2.1"
          xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/contact-2.0 contact-2.0.xsd">
            <contact:id>{cmd.contact.idRegistry}</contact:id>
          </contact:delete>
        </delete>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }
}
