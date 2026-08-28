package pl.elasticname.dialect.pl.mock

import org.junit.Assert._
import org.junit.Test
import pl.elasticname.dialect.pl.action.Read
import pl.elasticname.protocol.{Command, Contact, Domain, Host, Login, Paging, User}
import play.api.libs.json.{JsArray, JsBoolean, JsNumber, JsObject, JsString, Json}

import scala.xml.Elem

class EPPSimulatorTest {

  private val testUser = new User(
    id = 1,
    user = "testuser",
    accessType = "admin",
    priceList = 1,
    balance = 1000.0f,
    dns = List("ns1.adcelero.pl", "ns2.adcelero.pl"),
    dnsIp = List("192.0.2.1", "192.0.2.1")
  )

  private def createCmd(
                         cmdType: String,
                         domainName: String = "adcelerotestdomain.pl",
                         contactId: String = "ADC-100",
                         hostName: String = "ns1.adcelerotestdomain.pl"
                       ): Command = {
    new Command(
      name = cmdType,
      login = Login("software", "secret"),
      domain = new Domain(
        authinfo = Some("authPass123"),
        name = domainName,
        registrant = contactId,
        ns1 = Some("ns1.adcelero.pl"),
        ns2 = Some("ns2.adcelero.pl")
      ),
      raw = Json.obj("cmd" -> cmdType),
      user = testUser,
      paging = Paging(0, 10),
      contact = new Contact(
        idRegistry = contactId,
        name = "Jan Kowalski",
        organization = Some("Adcelero Sp. z o.o."),
        street = Some("Prosta 1"),
        postalInfo = Some("00-001"),
        city = Some("Warszawa"),
        countryCode = Some("PL"),
        phone = Some("+48.221234567"),
        fax = None,
        email = Some("biuro@adcelero.pl")
      ),
      host = new Host(
        name = hostName,
        address = "192.0.2.1",
        oldAddress = None,
        status = None,
        clientID = None,
        dateCreated = None,
        updateClientID = None,
        dateUpdated = None,
        dateTransfered = None
      )
    )
  }

  @Test
  def testDomainCheckAvailable(): Unit = {
    val cmd = createCmd("domainCheck", "wolnadomena2026.pl")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertTrue((json \ "success").as[Boolean])
    assertTrue((json \ "available").as[Boolean])
    assertEquals("wolnadomena2026.pl", (json \ "domain").as[String])
  }

  @Test
  def testDomainCheckTaken(): Unit = {
    val cmd = createCmd("domainCheck", "zajetadomena-taken.pl")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertTrue((json \ "success").as[Boolean])
    assertFalse((json \ "available").as[Boolean])
  }

  @Test
  def testDomainCheckError2302(): Unit = {
    val cmd = createCmd("domainCheck", "domena-error2302.pl")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertFalse((json \ "success").as[Boolean])
    assertTrue((json \ "msg").as[String].contains("already registered"))
  }

  @Test
  def testDomainCheckError2304Syntax(): Unit = {
    val cmd = createCmd("domainCheck", "domena-error2304.pl")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertFalse((json \ "success").as[Boolean])
    assertTrue((json \ "msg").as[String].contains("Invalid domain name syntax"))
  }

  @Test
  def testDomainCheckError2001Deposit(): Unit = {
    val cmd = createCmd("domainCheck", "domena-error2001.pl")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertFalse((json \ "success").as[Boolean])
    assertTrue((json \ "msg").as[String].contains("depozytowym"))
  }

  @Test
  def testTimeoutDetection(): Unit = {
    val cmdNormal = createCmd("domainCheck", "zwykladomena.pl")
    val cmdTimeout = createCmd("domainCheck", "domena-timeout-test.pl")

    assertFalse(EPPSimulator.isTimeout(cmdNormal))
    assertTrue(EPPSimulator.isTimeout(cmdTimeout))
  }

  @Test
  def testDomainRegisterSuccess(): Unit = {
    val cmd = createCmd("domainRegister", "noworejestrowana2026.pl")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertTrue((json \ "success").as[Boolean])
    assertTrue((json \ "createDate").asOpt[String].isDefined)
    assertTrue((json \ "expireDate").asOpt[String].isDefined)
  }

  @Test
  def testDomainRenewSuccess(): Unit = {
    val cmd = createCmd("domainRenew", "odnawianadomena2026.pl")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertTrue((json \ "success").as[Boolean])
    assertEquals("odnawianadomena2026.pl", (json \ "name").as[String])
    assertTrue((json \ "expireDate").asOpt[String].isDefined)
  }

  @Test
  def testDomainInfoSuccess(): Unit = {
    val cmd = createCmd("domainInfo", "infodomena2026.pl")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertTrue((json \ "success").as[Boolean])
    assertTrue((json \ "domain").isDefined)
  }

  @Test
  def testContactCreateSuccess(): Unit = {
    val cmd = createCmd("contactCreate", contactId = "ADC-KOWALSKI-01")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertTrue((json \ "success").as[Boolean])
    assertEquals("ADC-KOWALSKI-01", (json \ "registrant").as[String])
  }

  @Test
  def testHostCreateSuccess(): Unit = {
    val cmd = createCmd("hostCreate", hostName = "ns1.nowyhost2026.pl")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertTrue((json \ "success").as[Boolean])
    assertEquals("ns1.nowyhost2026.pl", (json \ "host").as[String])
  }

  @Test
  def testRegistrarBalance(): Unit = {
    val cmd = createCmd("RegistrarBalance")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertTrue((json \ "success").as[Boolean])
    assertEquals(15420.50, (json \ "balance").as[Double], 0.01)
  }

  @Test
  def testDomainTransferSuccess(): Unit = {
    val cmd = createCmd("domainTransfer", "transferdomena2026.pl")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertTrue((json \ "success").as[Boolean])
    assertEquals("transferdomena2026.pl", (json \ "name").as[String])
    assertEquals("serverApproved", (json \ "trStatus").as[String])
    assertTrue((json \ "exDate").asOpt[String].isDefined)
  }

  @Test
  def testDomainTransferInvalidAuthInfo(): Unit = {
    val cmd = createCmd("domainTransfer", "transferdomena2026.pl")
    cmd.domain.authinfo = Some("invalid-code")
    val xml = EPPSimulator.generateResponse(cmd)
    val json = Read(xml)

    assertFalse((json \ "success").as[Boolean])
    assertTrue((json \ "msg").as[String].contains("nieprawidłowy") || (json \ "msg").as[String].contains("Invalid"))
  }

  @Test
  def testDomainTransferTranslateXml(): Unit = {
    val cmd = createCmd("domainTransfer", "xmltransfer2026.pl")
    val xml = pl.elasticname.dialect.pl.action.Translate(cmd)
    val xmlStr = xml.toString()

    assertTrue(xmlStr.contains("<transfer op=\"request\">"))
    assertTrue(xmlStr.contains("<domain:name>xmltransfer2026.pl</domain:name>"))
    assertTrue(xmlStr.contains("<domain:pw>authPass123</domain:pw>"))
  }
}
