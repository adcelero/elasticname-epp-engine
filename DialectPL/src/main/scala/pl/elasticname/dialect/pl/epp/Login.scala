package pl.elasticname.dialect.pl.epp

import pl.elasticname.protocol.RegistryParams

import scala.xml.Elem

/**
  * Created by explorer on 07.11.2017.
  */
object Login {

  def apply(params:RegistryParams):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1 epp-2.1.xsd">
      <command>
        <login>
          <clID>{params.clientId}</clID>
          <pw>{params.password}</pw>
          <options>
            <version>1.0</version>
            <lang>en</lang>
          </options>
          <svcs>
            <objURI>http://www.dns.pl/nask-epp-schema/contact-2.1</objURI>
            <objURI>http://www.dns.pl/nask-epp-schema/host-2.1</objURI>
            <objURI>http://www.dns.pl/nask-epp-schema/domain-2.1</objURI>
            <objURI>http://www.dns.pl/nask-epp-schema/future-2.1</objURI>
            <svcExtension>
              <extURI>http://www.dns.pl/nask-epp-schema/extcon-2.1</extURI>
              <extURI>http://www.dns.pl/nask-epp-schema/extdom-2.1</extURI>
            </svcExtension>
          </svcs>
        </login>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def passwd(params:RegistryParams, password: String):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1 epp-2.1.xsd">
      <command>
        <login>
          <clID>{params.clientId}</clID>
          <pw>{params.password}</pw>
          <newPW>{password}</newPW>
          <options>
            <version>1.0</version>
            <lang>en</lang>
          </options>
          <svcs>
            <objURI>http://www.dns.pl/nask-epp-schema/contact-2.1</objURI>
            <objURI>http://www.dns.pl/nask-epp-schema/host-2.1</objURI>
            <objURI>http://www.dns.pl/nask-epp-schema/domain-2.1</objURI>
            <objURI>http://www.dns.pl/nask-epp-schema/future-2.1</objURI>
            <svcExtension>
              <extURI>http://www.dns.pl/nask-epp-schema/extcon-2.1</extURI>
              <extURI>http://www.dns.pl/nask-epp-schema/extdom-2.1</extURI>
            </svcExtension>
          </svcs>
        </login>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

}
