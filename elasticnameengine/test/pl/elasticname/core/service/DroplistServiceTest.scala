package pl.elasticname.core.service

import org.junit.Assert._
import org.junit.Test

class DroplistServiceTest {

  // We instantiate DroplistService without a live WSClient for pure logic testing of parser, extractor, scoring and fallback
  val service = new DroplistService()(scala.concurrent.ExecutionContext.global)

  @Test
  def testExtractDomainInfoShortAndTlds(): Unit = {
    // 1. Short domain with .pl
    val d1Opt = service.extractDomainInfo("dqd.pl", "2026-08-20")
    assertTrue(d1Opt.isDefined)
    val d1 = d1Opt.get
    assertEquals("dqd.pl", d1.domain)
    assertEquals("dqd", d1.nameWithoutTld)
    assertEquals(".pl", d1.tld)
    assertEquals(3, d1.length)
    assertTrue(d1.isShort)
    assertEquals("short", d1.category)
    assertTrue(d1.score >= 100) // 80 base + 15 alpha + 10 .pl = 105

    // 2. Short domain with second-level .com.pl
    val d2Opt = service.extractDomainInfo("bk.com.pl", "2026-08-20")
    assertTrue(d2Opt.isDefined)
    val d2 = d2Opt.get
    assertEquals("bk", d2.nameWithoutTld)
    assertEquals(".com.pl", d2.tld)
    assertEquals(2, d2.length)
    assertTrue(d2.isShort)

    // 3. Regional domain .radom.pl
    val d3Opt = service.extractDomainInfo("ee.radom.pl", "2026-08-20")
    assertTrue(d3Opt.isDefined)
    val d3 = d3Opt.get
    assertEquals("ee", d3.nameWithoutTld)
    assertEquals(".radom.pl", d3.tld)
    assertEquals(2, d3.length)
    assertTrue(d3.isShort)
  }

  @Test
  def testCategorizationKeywords(): Unit = {
    // Tech / AI keyword domain
    val techOpt = service.extractDomainInfo("cloudserver.pl", "2026-08-20")
    assertTrue(techOpt.isDefined)
    val tech = techOpt.get
    assertTrue(tech.isTechAi)
    assertFalse(tech.isShort)
    assertEquals("tech", tech.category)

    // E-Commerce keyword domain
    val ecomOpt = service.extractDomainInfo("supermarket-med.pl", "2026-08-20")
    assertTrue(ecomOpt.isDefined)
    val ecom = ecomOpt.get
    assertTrue(ecom.isEcommerce)
    assertEquals("ecommerce", ecom.category)
  }

  @Test
  def testScoringHierarchy(): Unit = {
    val shortTechScore = service.calculateScore("aipr", ".pl", 4, isShort = true, isTechAi = true, isEcommerce = false)
    val longRandomScore = service.calculateScore("longrandomsubdomain123", ".pl", 22, isShort = false, isTechAi = false, isEcommerce = false)

    assertTrue("Short tech domain must score significantly higher than long random domain", shortTechScore > longRandomScore)
    assertTrue(shortTechScore >= 110)
  }

  @Test
  def testParseDroplistContentWithHeader(): Unit = {
    val rawNaskData =
      """2026-08-20 08:14:22 MEST
        |
        |10bit.pl
        |aipr.pl
        |dqd.pl
        |longrandomsubdomainname123456789.pl
        |cloudhub.pl
        |bk.com.pl
        |invalid line with spaces.pl
        |# comment line
      """.stripMargin

    val snapshot = service.parseDroplistContent(rawNaskData)
    assertEquals("2026-08-20", snapshot.deleteDate)
    assertTrue(snapshot.totalScanned >= 5)
    assertTrue(snapshot.domains.nonEmpty)

    // Top domain should be one of the high scoring perełki
    val topDomain = snapshot.domains.head
    assertTrue(topDomain.score >= 100)

    val domainsList = snapshot.domains.map(_.domain)
    assertTrue(domainsList.contains("aipr.pl"))
    assertTrue(domainsList.contains("dqd.pl"))
    assertTrue(domainsList.contains("10bit.pl"))
    assertTrue(domainsList.contains("cloudhub.pl"))
  }

  @Test
  def testParseDroplistLimitMaxCurated(): Unit = {
    // Generate 300 domain lines
    val lines = (1 to 300).map(i => s"tech-domain-$i.pl").mkString("\n")
    val data = s"2026-08-21 08:00:00 MEST\n$lines"
    val snapshot = service.parseDroplistContent(data)

    assertEquals(300, snapshot.totalScanned)
    assertEquals(service.MAX_CURATED_DOMAINS, snapshot.domains.size)
  }

  @Test
  def testFallbackSnapshot(): Unit = {
    val fallback = service.fallbackSnapshot()
    assertNotNull(fallback)
    assertTrue(fallback.domains.nonEmpty)
    assertTrue(fallback.domains.exists(_.domain == "aipr.pl"))
    assertTrue(fallback.domains.exists(_.domain == "dev0.pl"))
  }

  @Test
  def testFetchHttpNaskLive(): Unit = {
    try {
      val content = service.fetchHttp(service.NASK_DROPLIST_URL)
      assertNotNull(content)
      assertTrue(content.length > 1000)
      val snapshot = service.parseDroplistContent(content)
      assertTrue("Should scan > 1000 domains from live NASK list", snapshot.totalScanned > 1000)
      assertTrue(snapshot.domains.nonEmpty)
      assertTrue(snapshot.deleteDate.matches("""\d{4}-\d{2}-\d{2}"""))
    } catch {
      case e: Exception =>
        // In case running in an environment without external internet
        println(s"Live NASK test skipped due to network: ${e.getMessage}")
    }
  }
}
