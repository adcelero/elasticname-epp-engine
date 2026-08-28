package pl.elasticname.core.model

import java.sql.Timestamp
import org.junit.Assert._
import org.junit.Test
import pl.elasticname.protocol.{Command, Contact, Domain, Host, Login, Paging, User}
import play.api.libs.json.Json

class InvoiceAndTransferTest {

  @Test
  def testInvoiceNumberFormatting(): Unit = {
    val date = Timestamp.valueOf("2026-08-17 12:30:00")
    val invoiceNumber = Invoices.formatInvoiceNumber(42, date)
    assertEquals("FV/2026/08/0042", invoiceNumber)

    val date2 = Timestamp.valueOf("2026-01-05 08:00:00")
    val invoiceNumber2 = Invoices.formatInvoiceNumber(1, date2)
    assertEquals("FV/2026/01/0001", invoiceNumber2)
  }

  @Test
  def testCommandFromJsonWithAuthInfo(): Unit = {
    val user = new User(1, "testuser@adcelero.pl", "web", 2, 100.0f, Nil, Nil)
    val cmdJson = Json.obj(
      "domain" -> Json.obj(
        "name" -> "transferowane.pl",
        "authinfo" -> "SecretAuth123!"
      )
    )

    val cmd = Command.fromJson("domainTransfer", cmdJson, user)
    assertEquals("domainTransfer", cmd.name)
    assertEquals("transferowane.pl", cmd.domain.name)
    assertTrue(cmd.domain.authinfo.isDefined)
    assertEquals("SecretAuth123!", cmd.domain.authinfo.get)
  }
}
