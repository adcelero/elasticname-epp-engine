package pl.elasticname.core.service

import java.io.IOException
import java.net.{HttpURLConnection, URL}
import java.security.cert.X509Certificate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicReference
import javax.inject.{Inject, Singleton}
import javax.net.ssl._
import play.api.Logger
import play.api.libs.json._

import scala.concurrent.{ExecutionContext, Future}
import scala.io.Source
import scala.util.control.NonFatal

case class DroplistDomain(
  domain: String,
  nameWithoutTld: String,
  tld: String,
  length: Int,
  category: String,
  score: Int,
  isShort: Boolean,
  isTechAi: Boolean,
  isEcommerce: Boolean,
  deleteDate: String
)

object DroplistDomain {
  implicit val format: OFormat[DroplistDomain] = Json.format[DroplistDomain]
}

case class DroplistSnapshot(
  fetchedAt: Long,
  deleteDate: String,
  domains: List[DroplistDomain],
  totalScanned: Int
)

object DroplistSnapshot {
  implicit val format: OFormat[DroplistSnapshot] = Json.format[DroplistSnapshot]
}

@Singleton
class DroplistService @Inject() (
)(implicit ec: ExecutionContext) {

  private val logger = Logger(this.getClass)

  val NASK_DROPLIST_URL = "https://dns.pl/deleted_domains.txt"
  val CACHE_TTL_MS = 6 * 3600 * 1000L // 6 godzin buforowania
  val MAX_CURATED_DOMAINS = 200 // Ograniczenie liczby perełek w DOM

  private val cache = new AtomicReference[Option[DroplistSnapshot]](None)

  val techKeywords: Set[String] = Set(
    "ai", "app", "dev", "cloud", "soft", "tech", "bot", "pay", "bit", "web", "data", "hub", "io", "saas", "code"
  )

  val ecommerceKeywords: Set[String] = Set(
    "sklep", "med", "auto", "eco", "pro", "dom", "fit", "care", "baza", "studio", "tax", "law", "shop", "fin", "vet"
  )

  val knownTlds: List[String] = List(
    ".com.pl", ".net.pl", ".org.pl", ".biz.pl", ".info.pl", ".waw.pl", ".sklep.pl", ".shop.pl",
    ".nieruchomosci.pl", ".edu.pl", ".gov.pl", ".warszawa.pl", ".krakow.pl", ".wroc.pl",
    ".poznan.pl", ".gda.pl", ".szczecin.pl", ".lodz.pl", ".lublin.pl", ".katowice.pl",
    ".bialystok.pl", ".torun.pl", ".slupsk.pl", ".radom.pl", ".aid.pl", ".agro.pl",
    ".turystyka.pl", ".med.pl", ".auto.pl", ".pl"
  )

  val fallbackDomains: List[String] = List(
    "aipr.pl", "dev0.pl", "dqd.pl", "cloudhub.pl", "medapp.pl", "ecobaza.pl",
    "autopro.pl", "softpay.pl", "bitcode.pl", "saasio.pl", "studiofit.pl", "webcare.pl",
    "vetmed.pl", "inwest.pl", "lawtax.pl", "gei.pl", "inz.pl", "lmt.pl", "oot.pl",
    "qwr.pl", "tzg.pl", "ybq.pl", "ycw.pl", "ygh.pl", "yhq.pl", "yuq.pl", "yyq.pl", "zld.pl",
    "10bit.pl", "183studio.pl", "20k.pl", "4maxpro.pl", "bk.com.pl", "ee.radom.pl"
  )

  private def createSslSocketFactory(): SSLSocketFactory = {
    val trustAllCerts: Array[TrustManager] = Array(
      new X509TrustManager {
        def getAcceptedIssuers: Array[X509Certificate] = Array.empty
        def checkClientTrusted(certs: Array[X509Certificate], authType: String): Unit = {}
        def checkServerTrusted(certs: Array[X509Certificate], authType: String): Unit = {}
      }
    )
    val sc = SSLContext.getInstance("TLS")
    sc.init(null, trustAllCerts, new java.security.SecureRandom())
    sc.getSocketFactory
  }

  private val allHostsValid: HostnameVerifier = new HostnameVerifier {
    def verify(hostname: String, session: SSLSession): Boolean = true
  }

  /**
    * Niezawodne pobieranie treści HTTP/HTTPS z obsługą SSL i timeoutem 10s
    */
  def fetchHttp(urlStr: String): String = {
    val url = new URL(urlStr)
    val conn = url.openConnection().asInstanceOf[HttpURLConnection]

    conn match {
      case httpsConn: HttpsURLConnection =>
        httpsConn.setSSLSocketFactory(createSslSocketFactory())
        httpsConn.setHostnameVerifier(allHostsValid)
      case _ =>
    }

    conn.setRequestMethod("GET")
    conn.setConnectTimeout(10000)
    conn.setReadTimeout(10000)
    conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
    conn.setRequestProperty("Accept", "text/plain,text/html,*/*")
    conn.setRequestProperty("Accept-Charset", "UTF-8")
    conn.setInstanceFollowRedirects(true)

    val responseCode = conn.getResponseCode
    if (responseCode >= 200 && responseCode < 300) {
      val in = conn.getInputStream
      try {
        val source = Source.fromInputStream(in, "UTF-8")
        try {
          source.mkString
        } finally {
          source.close()
        }
      } finally {
        in.close()
      }
    } else {
      throw new IOException(s"HTTP request to $urlStr failed with status code $responseCode")
    }
  }

  /**
    * Pobiera i zwraca zbuforowany lub świeży snapshot domen wygasających z NASK
    */
  def getDroplist(category: String = "all"): Future[DroplistSnapshot] = {
    cache.get() match {
      case Some(snapshot) if (System.currentTimeMillis() - snapshot.fetchedAt) < CACHE_TTL_MS =>
        Future.successful(snapshot)
      case _ =>
        fetchAndRefresh()
    }
  }

  /**
    * Wymusza asynchroniczne odświeżenie listy z serwerów NASK
    */
  def fetchAndRefresh(): Future[DroplistSnapshot] = {
    Future {
      try {
        val content = fetchHttp(NASK_DROPLIST_URL)
        if (content != null && content.trim.nonEmpty) {
          val snapshot = parseDroplistContent(content)
          cache.set(Some(snapshot))
          logger.info(s"[DroplistService] Pomyślnie pobrano i przetworzono ${snapshot.totalScanned} domen z NASK (Perełki: ${snapshot.domains.size})")
          snapshot
        } else {
          logger.warn(s"[DroplistService] Pusta treść z serwera NASK. Używam bufora lub fallbacku.")
          fallbackSnapshot()
        }
      } catch {
        case NonFatal(e) =>
          logger.error(s"[DroplistService] Błąd podczas pobierania deleted_domains.txt z NASK: ${e.getMessage}. Uruchamiam fallback.", e)
          fallbackSnapshot()
      }
    }(ec)
  }

  /**
    * Parsuje treść pliku tekstowego z rejestru NASK
    */
  def parseDroplistContent(content: String): DroplistSnapshot = {
    val lines: List[String] = content.split("\n").map(_.trim).filter(_.nonEmpty).toList
    val dateRegex = """(\d{4}-\d{2}-\d{2})""".r

    val (headerDate: String, domainLines: List[String]) = lines match {
      case head :: tail if head.contains("MEST") || head.contains("CEST") || head.contains("MET") || head.contains("CET") || dateRegex.findFirstIn(head).isDefined =>
        val extracted = dateRegex.findFirstIn(head).getOrElse(LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE))
        (extracted, tail)
      case all =>
        (LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE), all)
    }

    val validDomainLines = domainLines.filterNot(l => l.startsWith("#") || l.contains(" ") || !l.contains("."))
    val totalScanned = validDomainLines.size

    val scoredDomains = validDomainLines.flatMap { raw =>
      val domainName = raw.toLowerCase
      extractDomainInfo(domainName, headerDate)
    }

    // Filtrujemy tylko perełki: krótkie (<=5), tech/AI, e-commerce lub o wysokim scoringu
    val curated = scoredDomains.filter(d => d.isShort || d.isTechAi || d.isEcommerce || d.score >= 40)
      .sortWith((a, b) =>
        if (a.score != b.score) a.score > b.score
        else if (a.length != b.length) a.length < b.length
        else a.domain < b.domain
      )

    val topCurated = curated.take(MAX_CURATED_DOMAINS)

    DroplistSnapshot(
      fetchedAt = System.currentTimeMillis(),
      deleteDate = headerDate,
      domains = topCurated,
      totalScanned = totalScanned
    )
  }

  /**
    * Ekstrakcja informacji o domenie, kategoryzacja i scoring
    */
  def extractDomainInfo(domain: String, deleteDate: String): Option[DroplistDomain] = {
    val clean = domain.trim.toLowerCase
    val matchingTld = knownTlds.find(tld => clean.endsWith(tld))

    val (nameWithoutTld, tld) = matchingTld match {
      case Some(suffix) =>
        (clean.substring(0, clean.length - suffix.length), suffix)
      case None =>
        val firstDot = clean.indexOf('.')
        if (firstDot > 0) (clean.substring(0, firstDot), clean.substring(firstDot))
        else (clean, "")
    }

    if (nameWithoutTld.isEmpty) {
      None
    } else {
      val length = nameWithoutTld.length
      val isShort = length <= 5
      val isTechAi = techKeywords.exists(k => nameWithoutTld.contains(k))
      val isEcommerce = ecommerceKeywords.exists(k => nameWithoutTld.contains(k))

      val category = if (isShort) "short"
      else if (isTechAi) "tech"
      else if (isEcommerce) "ecommerce"
      else "other"

      val score = calculateScore(nameWithoutTld, tld, length, isShort, isTechAi, isEcommerce)

      Some(DroplistDomain(
        domain = clean,
        nameWithoutTld = nameWithoutTld,
        tld = tld,
        length = length,
        category = category,
        score = score,
        isShort = isShort,
        isTechAi = isTechAi,
        isEcommerce = isEcommerce,
        deleteDate = deleteDate
      ))
    }
  }

  /**
    * Algorytm scoringu atrakcyjności domen
    */
  def calculateScore(
    name: String,
    tld: String,
    length: Int,
    isShort: Boolean,
    isTechAi: Boolean,
    isEcommerce: Boolean
  ): Int = {
    var score = 0

    // Bazowy score ze względu na długość
    if (length <= 2) score += 100
    else if (length == 3) score += 80
    else if (length == 4) score += 65
    else if (length == 5) score += 50
    else if (length <= 8) score += 30
    else if (length <= 12) score += 15
    else score += 5

    // Bonus za same litery (brak myślników i cyfr)
    if (name.forall(_.isLetter)) score += 15

    // Bonus za rozszerzenie główne .pl
    if (tld == ".pl") score += 10

    // Bonus za branżowe słowa kluczowe
    if (isTechAi) score += 25
    if (isEcommerce) score += 20

    // Bonus za idealne dopasowanie słowa kluczowego
    if (techKeywords.contains(name) || ecommerceKeywords.contains(name)) score += 50

    // Bonus za prefiks lub sufiks ze słowem kluczowym
    if (techKeywords.exists(k => name.startsWith(k) || name.endsWith(k)) ||
        ecommerceKeywords.exists(k => name.startsWith(k) || name.endsWith(k))) {
      score += 10
    }

    score
  }

  /**
    * Bezpieczny fallback snapshot w razie braku łączności
    */
  def fallbackSnapshot(): DroplistSnapshot = {
    cache.get().getOrElse {
      val today = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
      val parsedFallback = fallbackDomains.flatMap(d => extractDomainInfo(d, today))
        .sortWith((a, b) =>
          if (a.score != b.score) a.score > b.score
          else if (a.length != b.length) a.length < b.length
          else a.domain < b.domain
        )

      val snapshot = DroplistSnapshot(
        fetchedAt = System.currentTimeMillis(),
        deleteDate = today,
        domains = parsedFallback,
        totalScanned = fallbackDomains.size
      )
      cache.set(Some(snapshot))
      snapshot
    }
  }
}
