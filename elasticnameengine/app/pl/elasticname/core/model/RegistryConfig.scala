package pl.elasticname.core.model

import com.typesafe.config.ConfigFactory
import pl.elasticname.protocol.RegistryParams
import slick.jdbc.GetResult
import slick.jdbc.MySQLProfile.api._

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global

/**
  * Created by explorer on 07.11.2017.
  */
object RegistryConfig {

  def currentMode: String = {
    val cfg = ConfigFactory.load()
    if (cfg.hasPath("app.registry_mode")) cfg.getString("app.registry_mode").toLowerCase
    else "mock"
  }

  def registryKey(tld: String, mode: String = currentMode): String = {
    mode.toLowerCase match {
      case "ote" | "test" => s"${tld}_test"
      case "prod" | "production" => tld
      case "mock" => s"${tld}_test"
      case _ => tld
    }
  }

  def defaultMockParams(tld: String): RegistryParams = new RegistryParams(
    clientId = "software_test",
    password = "ote_test_password_123",
    changePasswordAtLogin = false,
    url = "https://ote-epp.dns.pl/registry/epp",
    contactPrefix = "ADC",
    defaultDns = List("ns1.adcelero.pl", "ns2.adcelero.pl"),
    defaultDnsIp = List("192.0.2.1", "192.0.2.1")
  )

  implicit val parser:GetResult[RegistryParams] = GetResult(param => new RegistryParams(
    clientId = param.nextString,
    password = param.nextString,
    changePasswordAtLogin = param.nextBoolean,
    url = param.nextString,
    contactPrefix = param.nextString,
    defaultDns = {
      val dns = param.nextStringOption
      if (dns.isDefined && dns.get.nonEmpty) dns.get.split(";").toList else List[String]()
    },
    defaultDnsIp = {
      val dns = param.nextStringOption
      if (dns.isDefined && dns.get.nonEmpty) dns.get.split(";").toList else List[String]()
    }
  ))

  def byTld(tld: String, mode: String = currentMode): Future[RegistryParams] = {
    val regKey = registryKey(tld, mode)

    DB.db.run(
      sql"""select client_id, password, change_password_at_login, url, contact_prefix, name_servers, name_servers_ip
           from registry_params where registry=$regKey""".as[RegistryParams].head
    ).recoverWith {
      case ex: Throwable if mode.toLowerCase == "mock" =>
        Future.successful(defaultMockParams(tld))
    }
  }

  def savePasswordFrom(config: RegistryParams): Future[Boolean] = {
    DB.db.run(
      sqlu"""
             update registry_params set password=${config.password},change_password_at_login=0
                                    where url=${config.url}
        """
    ).map(saved => saved > 0)
  }
}

