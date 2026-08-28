package pl.elasticname.dialect.pl.transport

import akka.actor.ActorRef
import org.junit.Assert._
import org.junit.Test
import pl.elasticname.protocol.{Command, Contact, Domain, Host, Login, Paging, User}
import play.api.libs.json.{JsBoolean, Json}

import scala.concurrent.Await
import scala.concurrent.duration._

class MockTransportTest {

  private val mockTransport = new MockTransport()

  private val testUser = new User(
    id = 1,
    user = "testuser",
    accessType = "admin",
    priceList = 1,
    balance = 1000.0f,
    dns = List("ns1.adcelero.pl", "ns2.adcelero.pl"),
    dnsIp = List("192.0.2.1", "192.0.2.1")
  )

  private def createCmd(cmdType: String, domainName: String): Command = {
    new Command(
      name = cmdType,
      login = Login("software", "secret"),
      domain = new Domain(
        authinfo = Some("authPass123"),
        name = domainName,
        registrant = "ADC-100",
        ns1 = Some("ns1.adcelero.pl"),
        ns2 = Some("ns2.adcelero.pl")
      ),
      raw = Json.obj("cmd" -> cmdType),
      user = testUser,
      paging = Paging(0, 10),
      contact = new Contact(
        idRegistry = "ADC-100",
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
        name = "ns1.adcelerotestdomain.pl",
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
  def testMockTransportAsyncExecution(): Unit = {
    val cmd = createCmd("domainCheck", "adcelero-mock-transport-test.pl")
    val future = mockTransport(cmd, ActorRef.noSender)
    val result = Await.result(future, 5.seconds)

    assertTrue((result \ "success").as[Boolean])
    assertTrue((result \ "available").as[Boolean])
  }

  @Test
  def testMockTransportTimeoutFailure(): Unit = {
    val cmd = createCmd("domainCheck", "domena-timeout-trigger.pl")
    val future = mockTransport(cmd, ActorRef.noSender)

    var exceptionThrown = false
    try {
      Await.result(future, 5.seconds)
    } catch {
      case ex: java.util.concurrent.TimeoutException =>
        exceptionThrown = true
      case _: Throwable =>
        exceptionThrown = true
    }

    assertTrue(exceptionThrown)
  }
}
