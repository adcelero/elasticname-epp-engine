package pl.elasticname.protocol.syntax

import org.junit.Assert._
import org.junit.Test
import pl.elasticname.protocol.syntax.NameExtensions._

class NameExtensionsTest {

  @Test
  def domainNamePart():Unit = {

    assertEquals("jakas-domena", "jakas-domena.com.pl".headLevel)
    assertEquals(".com.pl", "jakas-domena.com.pl".tailLevel)
    assertEquals("pl", "dns.rzeszow.pl".tld)
    assertFalse("dns.pl".isIDN)
    assertTrue("gżegżółka.pl".isIDN)
    assertTrue("häuser.pl".isIDN)
  }
}
