package pl.elasticname.dialect.pl.mock

import java.text.SimpleDateFormat
import java.util.Date
import pl.elasticname.protocol.Command
import scala.xml.Elem

/**
  * Wbudowany Symulator EPP (NASK EPP 2.1 Protocol Simulator)
  * Umożliwia bezpieczne, odizolowane testowanie i hartowanie aplikacji
  * bez konieczności połączenia z serwerami NASK ani certyfikatów mTLS.
  */
object EPPSimulator {

  private val isoFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.0'Z'")
  private val dateFormat = new SimpleDateFormat("yyyy-MM-dd")

  def isTimeout(cmd: Command): Boolean = {
    val dName = if (cmd.domain != null && cmd.domain.name != null) cmd.domain.name.toLowerCase else ""
    val cName = if (cmd.contact != null && cmd.contact.idRegistry != null) cmd.contact.idRegistry.toLowerCase else ""
    val hName = if (cmd.host != null && cmd.host.name != null) cmd.host.name.toLowerCase else ""

    dName.contains("timeout") || dName.contains("delay") ||
      cName.contains("timeout") || cName.contains("delay") ||
      hName.contains("timeout") || hName.contains("delay")
  }

  def generateResponse(cmd: Command): Elem = {
    val dName = if (cmd.domain != null && cmd.domain.name != null) cmd.domain.name.toLowerCase else ""
    val now = new Date()
    val oneYearLater = new Date(now.getTime + 365L * 24 * 3600 * 1000)
    val nowIso = isoFormat.format(now)
    val oneYearLaterIso = isoFormat.format(oneYearLater)
    val oneYearLaterDate = dateFormat.format(oneYearLater)

    // Symulacja błędów NASK EPP na podstawie wzorca nazwy
    if (dName.contains("error2302")) {
      return errorXml("2302", "Object exists", "Domain already registered in NASK registry")
    } else if (dName.contains("error2304") || dName.contains("syntax_error")) {
      return errorXml("2304", "Parameter value range error", "Invalid domain name syntax or prohibited characters")
    } else if (dName.contains("error2001") || dName.contains("nofunds") || dName.contains("depozyt")) {
      return errorXml("2001", "Command syntax error", "Brak wystarczajacych srodkow na koncie depozytowym NASK")
    }

    cmd.name match {
      case "domainCheck" =>
        val isTaken = dName.contains("taken") || dName.contains("zajeta") || dName.contains("occupied") || dName.contains("registered")
        val availAttr = if (isTaken) "0" else "1"
        <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
          <response>
            <result code="1000">
              <msg>Command completed successfully</msg>
            </result>
            <resData>
              <domain:chkData xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1">
                <domain:cd>
                  <domain:name avail={availAttr}>{cmd.domain.name}</domain:name>
                </domain:cd>
              </domain:chkData>
            </resData>
            <trID>
              <clTRID>software</clTRID>
              <svTRID>MOCK-CHECK-SUCCESS</svTRID>
            </trID>
          </response>
        </epp>

      case "domainRegister" | "domainRegisterNoCheck" | "domainBook" =>
        if (dName.contains("taken") || dName.contains("zajeta")) {
          errorXml("2302", "Object exists", "Domain already registered in NASK registry")
        } else {
          <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
            <response>
              <result code="1000">
                <msg>Command completed successfully</msg>
              </result>
              <resData>
                <domain:creData xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1">
                  <domain:name>{cmd.domain.name}</domain:name>
                  <domain:crDate>{nowIso}</domain:crDate>
                  <domain:exDate>{oneYearLaterIso}</domain:exDate>
                </domain:creData>
              </resData>
              <trID>
                <clTRID>software</clTRID>
                <svTRID>MOCK-CREATE-SUCCESS</svTRID>
              </trID>
            </response>
          </epp>
        }

      case "domainRenew" | "domainReactivate" =>
        <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
          <response>
            <result code="1000">
              <msg>Command completed successfully</msg>
            </result>
            <resData>
              <domain:renData xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1">
                <domain:name>{cmd.domain.name}</domain:name>
                <domain:exDate>{oneYearLaterDate}</domain:exDate>
              </domain:renData>
            </resData>
            <trID>
              <clTRID>software</clTRID>
              <svTRID>MOCK-RENEW-SUCCESS</svTRID>
            </trID>
          </response>
        </epp>

      case "domainTransfer" =>
        val auth = if (cmd.domain != null && cmd.domain.authinfo != null && cmd.domain.authinfo.isDefined) cmd.domain.authinfo.get else ""
        if (auth.isEmpty || auth.toLowerCase.contains("invalid") || auth.toLowerCase.contains("wrong") || auth.toLowerCase.contains("bad") || dName.contains("invalidauth") || dName.contains("badauth")) {
          errorXml("2202", "Invalid authorization information", "Podany kod AuthInfo jest nieprawidłowy")
        } else {
          <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
            <response>
              <result code="1000">
                <msg>Command completed successfully</msg>
              </result>
              <resData>
                <domain:trnData xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1">
                  <domain:name>{cmd.domain.name}</domain:name>
                  <domain:trStatus>serverApproved</domain:trStatus>
                  <domain:reID>software</domain:reID>
                  <domain:reDate>{nowIso}</domain:reDate>
                  <domain:acID>software</domain:acID>
                  <domain:acDate>{nowIso}</domain:acDate>
                  <domain:exDate>{oneYearLaterDate}</domain:exDate>
                </domain:trnData>
              </resData>
              <trID>
                <clTRID>software</clTRID>
                <svTRID>MOCK-TRANSFER-SUCCESS</svTRID>
              </trID>
            </response>
          </epp>
        }

      case "domainInfo" =>
        val regId = if (cmd.domain.registrant.nonEmpty) cmd.domain.registrant else "ADC-MOCK-REG"
        val ns1 = cmd.domain.ns1.getOrElse("ns1.adcelero.pl")
        val ns2 = cmd.domain.ns2.getOrElse("ns2.adcelero.pl")
        <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
          <response>
            <result code="1000">
              <msg>Command completed successfully</msg>
            </result>
            <resData>
              <domain:infData xmlns:domain="http://www.dns.pl/nask-epp-schema/domain-2.1">
                <domain:name hosts="all">{cmd.domain.name}</domain:name>
                <domain:roid>MOCK-ROID-12345</domain:roid>
                <domain:status s="ok"/>
                <domain:registrant>{regId}</domain:registrant>
                <domain:ns>
                  <domain:hostObj>{ns1}</domain:hostObj>
                  <domain:hostObj>{ns2}</domain:hostObj>
                </domain:ns>
                <domain:clID>software</domain:clID>
                <domain:crDate>{nowIso}</domain:crDate>
                <domain:exDate>{oneYearLaterIso}</domain:exDate>
                <domain:authInfo>
                  <domain:pw>mockAuthInfo123</domain:pw>
                </domain:authInfo>
              </domain:infData>
            </resData>
            <trID>
              <clTRID>software</clTRID>
              <svTRID>MOCK-INFO-SUCCESS</svTRID>
            </trID>
          </response>
        </epp>

      case "changeRegistrant" | "autoRenewDisable" | "domainDelegate" | "domainDelete" =>
        successXml("MOCK-DOMAIN-UPDATE-SUCCESS")

      case "contactCreate" =>
        val cId = if (cmd.contact != null && cmd.contact.idRegistry.nonEmpty) cmd.contact.idRegistry else "ADC-MOCK-CONTACT"
        <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
          <response>
            <result code="1000">
              <msg>Command completed successfully</msg>
            </result>
            <resData>
              <contact:creData xmlns:contact="http://www.dns.pl/nask-epp-schema/contact-2.1">
                <contact:id>{cId}</contact:id>
                <contact:crDate>{nowIso}</contact:crDate>
              </contact:creData>
            </resData>
            <trID>
              <clTRID>software</clTRID>
              <svTRID>MOCK-CONTACT-CREATE-SUCCESS</svTRID>
            </trID>
          </response>
        </epp>

      case "contactInfo" =>
        val cId = if (cmd.contact != null && cmd.contact.idRegistry.nonEmpty) cmd.contact.idRegistry else "ADC-MOCK-CONTACT"
        <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
          <response>
            <result code="1000">
              <msg>Command completed successfully</msg>
            </result>
            <resData>
              <contact:infData xmlns:contact="http://www.dns.pl/nask-epp-schema/contact-2.1">
                <contact:id>{cId}</contact:id>
                <contact:status s="ok"/>
                <contact:postalInfo type="loc">
                  <contact:name>Jan Kowalski</contact:name>
                  <contact:addr>
                    <contact:street>Prosta 1</contact:street>
                    <contact:city>Warszawa</contact:city>
                    <contact:pc>00-001</contact:pc>
                    <contact:cc>PL</contact:cc>
                  </contact:addr>
                </contact:postalInfo>
                <contact:email>kontakt@adcelero.pl</contact:email>
              </contact:infData>
            </resData>
            <trID>
              <clTRID>software</clTRID>
              <svTRID>MOCK-CONTACT-INFO-SUCCESS</svTRID>
            </trID>
          </response>
        </epp>

      case "contactDelete" =>
        successXml("MOCK-CONTACT-DELETE-SUCCESS")

      case "hostCreate" =>
        val hName = if (cmd.host != null && cmd.host.name.nonEmpty) cmd.host.name else "ns1.mockdomain.pl"
        <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
          <response>
            <result code="1000">
              <msg>Command completed successfully</msg>
            </result>
            <resData>
              <host:creData xmlns:host="http://www.dns.pl/nask-epp-schema/host-2.1">
                <host:name>{hName}</host:name>
                <host:crDate>{nowIso}</host:crDate>
              </host:creData>
            </resData>
            <trID>
              <clTRID>software</clTRID>
              <svTRID>MOCK-HOST-CREATE-SUCCESS</svTRID>
            </trID>
          </response>
        </epp>

      case "hostInfo" =>
        val hName = if (cmd.host != null && cmd.host.name.nonEmpty) cmd.host.name else "ns1.mockdomain.pl"
        <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
          <response>
            <result code="1000">
              <msg>Command completed successfully</msg>
            </result>
            <resData>
              <host:infData xmlns:host="http://www.dns.pl/nask-epp-schema/host-2.1">
                <host:name>{hName}</host:name>
                <host:status s="ok"/>
              </host:infData>
            </resData>
            <trID>
              <clTRID>software</clTRID>
              <svTRID>MOCK-HOST-INFO-SUCCESS</svTRID>
            </trID>
          </response>
        </epp>

      case "hostUpdate" =>
        successXml("MOCK-HOST-UPDATE-SUCCESS")

      case "RegistrarBalance" =>
        <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
          <response>
            <result code="1000">
              <msg>Command completed successfully</msg>
            </result>
            <extension>
              <reportData>
                <paymentFundsDataRsp>
                  <paymentFundsData>
                    <accountType>DOMAIN</accountType>
                    <currentBalance>15420.50</currentBalance>
                    <futureBalance>15420.50</futureBalance>
                    <offsetLimit>0.00</offsetLimit>
                  </paymentFundsData>
                </paymentFundsDataRsp>
              </reportData>
            </extension>
            <trID>
              <clTRID>software</clTRID>
              <svTRID>MOCK-BALANCE-SUCCESS</svTRID>
            </trID>
          </response>
        </epp>

      case "ListDomains" | "GetReport" =>
        successXml("MOCK-REPORT-SUCCESS")

      case _ =>
        successXml("MOCK-GENERIC-SUCCESS")
    }
  }

  private def successXml(svTrid: String): Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
      <response>
        <result code="1000">
          <msg>Command completed successfully</msg>
        </result>
        <trID>
          <clTRID>software</clTRID>
          <svTRID>{svTrid}</svTRID>
        </trID>
      </response>
    </epp>
  }

  def errorXml(code: String, msg: String, reason: String): Elem = {
    <epp xmlns="http://www.dns.pl/nask-epp-schema/epp-2.1">
      <response>
        <result code={code}>
          <msg>{msg}</msg>
          <extValue>
            <reason>{reason}</reason>
          </extValue>
        </result>
        <trID>
          <clTRID>software</clTRID>
          <svTRID>MOCK-ERR-{code}</svTRID>
        </trID>
      </response>
    </epp>
  }
}
