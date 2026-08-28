package pl.elasticname.dialect.pl

import org.junit.Assert._
import org.junit.Test
import pl.elasticname.dialect.pl.action.{Read, Translate}
import pl.elasticname.dialect.pl.epp.domain.Create
import pl.elasticname.protocol.{Command, Contact, Domain, Host, Login, Paging, User}
import play.api.libs.json.Json

class DefensiveDialectTest {

  private val testUser = new User(
    id = 1,
    user = "testuser",
    accessType = "admin",
    priceList = 1,
    balance = 1000.0f,
    dns = List("ns1.adcelero.pl", "ns2.adcelero.pl"),
    dnsIp = List("192.0.2.1", "192.0.2.1")
  )

  private def createCmdWithDomain(domain: Domain): Command = {
    new Command(
      name = "domainRegister",
      login = Login("software", "secret"),
      domain = domain,
      raw = Json.obj("cmd" -> "domainRegister"),
      user = testUser,
      paging = Paging(0, 10),
      contact = new Contact("ADC-100"),
      host = new Host("ns1.adcelero.pl")
    )
  }

  @Test
  def testCreateWriteWithNoneNsAndAuth(): Unit = {
    val domain = new Domain(
      authinfo = None,
      name = "defensivedomain.pl",
      registrant = "ADC-100",
      ns1 = None,
      ns2 = None,
      contactAdmin = None,
      contactTech = None
    )
    val cmd = createCmdWithDomain(domain)
    val xml = Create.write(cmd)
    val xmlStr = xml.toString()

    assertTrue(xmlStr.contains("<domain:name>defensivedomain.pl</domain:name>"))
    assertTrue(xmlStr.contains("<domain:registrant>ADC-100</domain:registrant>"))
    // AuthInfo should have generated fallback string and not thrown NoSuchElementException
    assertTrue(xmlStr.contains("<domain:authInfo>"))
    assertFalse(xmlStr.contains("<domain:contact type=\"admin\">"))
    assertFalse(xmlStr.contains("<domain:contact type=\"tech\">"))
  }

  @Test
  def testCreateWriteContactTechIndependentOfAdmin(): Unit = {
    val domainOnlyTech = new Domain(
      authinfo = Some("techPass"),
      name = "techonly.pl",
      registrant = "ADC-TECH",
      contactAdmin = None,
      contactTech = Some("TECH-USER-99")
    )
    val cmdOnlyTech = createCmdWithDomain(domainOnlyTech)
    val xmlTech = Create.write(cmdOnlyTech).toString()

    assertFalse(xmlTech.contains("<domain:contact type=\"admin\">"))
    assertTrue(xmlTech.contains("<domain:contact type=\"tech\">TECH-USER-99</domain:contact>"))

    val domainOnlyAdmin = new Domain(
      authinfo = Some("adminPass"),
      name = "adminonly.pl",
      registrant = "ADC-ADMIN",
      contactAdmin = Some("ADMIN-USER-11"),
      contactTech = None
    )
    val cmdOnlyAdmin = createCmdWithDomain(domainOnlyAdmin)
    val xmlAdmin = Create.write(cmdOnlyAdmin).toString()

    assertTrue(xmlAdmin.contains("<domain:contact type=\"admin\">ADMIN-USER-11</domain:contact>"))
    assertFalse(xmlAdmin.contains("<domain:contact type=\"tech\">"))
  }

  @Test
  def testTranslateMalformedXmlGives2001(): Unit = {
    val malformedXml = "<broken><xml>no closing tags"
    val resultElem = Translate(malformedXml)
    val code = (resultElem \\ "result" \ "@code").text

    assertEquals("2001", code)
  }

  @Test
  def testReadSafeWithInvalidErrorCode(): Unit = {
    val xmlWithInvalidCode = <epp><response><result code="NOT_A_NUMBER"><msg>Unknown error</msg></result></response></epp>
    val json = Read(xmlWithInvalidCode)

    assertFalse((json \ "success").as[Boolean])
  }

  @Test
  def testReadSafeWithReloginCode2002(): Unit = {
    val xml2002 = <epp><response><result code="2002"><msg>Session invalid or expired</msg></result></response></epp>
    val json = Read(xml2002)

    assertFalse((json \ "success").as[Boolean])
    assertTrue((json \ "relogin").as[Boolean])
  }
}
