package pl.elasticname.core.dns

import java.io.File
import java.nio.file.{Files, Paths}
import org.junit.Assert._
import org.junit.Test
import pl.elasticname.core.dns.Records._

class DnsTest {

  @Test
  def testZoneDefinitionAndSave(): Unit = {
    val tempDir = Files.createTempDirectory("dns_test")
    val zoneFile = tempDir.resolve("testdomain.pl.db")

    val zone = Zone(
      forDomain = "testdomain.pl",
      A("testdomain.pl.", "1.2.3.4"),
      NS("testdomain.pl.", "ns1.adcelero.pl."),
      NS("testdomain.pl.", "ns2.adcelero.pl."),
      MX("testdomain.pl.", "10 mail.testdomain.pl.")
    )

    val saved = Zone.saveTo(zoneFile, zone)
    assertTrue(saved)
    assertTrue(Files.exists(zoneFile))

    val content = new String(Files.readAllBytes(zoneFile), "UTF-8")
    assertTrue(content.contains("SOA"))
    assertTrue(content.contains("ns1.adcelero.pl."))
    assertTrue(content.contains("1.2.3.4"))
    assertTrue(content.contains("mail.testdomain.pl."))

    // Cleanup
    Files.deleteIfExists(zoneFile)
    Files.deleteIfExists(tempDir)
  }

  @Test
  def testEnsureNamedConfEntry(): Unit = {
    val tempDir = Files.createTempDirectory("named_conf_test")
    val namedConf = tempDir.resolve("named.conf.local")

    val zoneFileStr = "/etc/bind/mojafirma.pl.db"
    val res1 = Zone.ensureNamedConfEntry("mojafirma.pl", zoneFileStr, namedConf.toString)
    assertTrue(res1)

    val content1 = new String(Files.readAllBytes(namedConf), "UTF-8")
    assertTrue(content1.contains("""zone "mojafirma.pl""""))
    assertTrue(content1.contains(s"""file "$zoneFileStr""""))

    // Second call should be idempotent (no duplicate entry)
    val res2 = Zone.ensureNamedConfEntry("mojafirma.pl", zoneFileStr, namedConf.toString)
    assertTrue(res2)

    val content2 = new String(Files.readAllBytes(namedConf), "UTF-8")
    val occurrences = (content2.length - content2.replace("""zone "mojafirma.pl"""", "").length) / """zone "mojafirma.pl"""".length
    assertEquals(1, occurrences)

    // Cleanup
    Files.deleteIfExists(namedConf)
    Files.deleteIfExists(tempDir)
  }

  @Test
  def testReloadBindGracefulFallback(): Unit = {
    // Should not throw exception and handle fallback gracefully
    val result = Zone.reloadBind("nonexistentdomain.pl")
    // Either true if rndc is available or false if graceful fallback, never throws uncaught exception
    assertNotNull(java.lang.Boolean.valueOf(result))
  }
}
