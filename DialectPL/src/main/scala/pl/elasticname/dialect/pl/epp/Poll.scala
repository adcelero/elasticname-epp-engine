package pl.elasticname.dialect.pl.epp

import scala.xml.Elem

/**
  * Created by explorer on 04.02.2018.
  */
object Poll {

  def req(): Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
   epp-2.1.xsd">
      <command>
        <poll op="req"/>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }

  def ack(msgID: String):Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
   epp-2.1.xsd">
      <command>
        <poll op="ack" msgID={msgID}/>
        <clTRID>software</clTRID>
      </command>
    </epp>
  }
}
