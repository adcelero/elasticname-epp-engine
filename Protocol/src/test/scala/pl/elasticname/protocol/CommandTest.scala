package pl.elasticname.protocol

import org.junit.Test
import org.junit.Assert._
import play.api.libs.json.Json

class CommandTest {

  @Test
  def fromJson(): Unit = {

    val command =  Command.fromJson(
      "domainInfo",
      Json.obj(
        "user" -> "testuser",
        "password" -> "testpassword",
        "domain" -> Json.obj(
          "name" -> "domenatestowa.pl",
          "ns1" -> "ns1.testowy.pl"
        )
      ),
      new User(
        id = 123,
        user = "testuser",
        accessType = "whatever",
        priceList = 1,
        balance = 0,
        dns = List[String](),
        dnsIp = List[String]()
      )
    )

    assertEquals("domenatestowa.pl" ,command.domain.name)
    assertEquals(Some("ns1.testowy.pl"), command.domain.ns1)
    assertEquals(None, command.domain.ns2)
    assertEquals("", command.contact.idRegistry)
  }
}
