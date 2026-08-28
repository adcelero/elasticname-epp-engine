package pl.elasticname.dialect.pl.epp

import scala.xml.Elem

/**
  * Created by explorer on 07.11.2017.
  */
object Greet {

  def apply():Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://www.dns.pl/nask-epp-schema/epp-2.1
     epp-2.1.xsd">
      <hello/>
    </epp>
  }
}
