package pl.elasticname.web.client

import java.sql.{Date, Timestamp}
import java.time.LocalDateTime

import akka.actor.ActorSystem
import akka.pattern.ask
import akka.util.Timeout
import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.dns.{DNS, Zone, ZoneDefinition}
import pl.elasticname.core.dns.Records._
import pl.elasticname.core.model._
import pl.elasticname.core.security.SecuredController
import pl.elasticname.core.service.{ContactService, DomainService, HostService}
import pl.elasticname.protocol._
import pl.elasticname.protocol.syntax.JsExpressions._
import play.api.Logger
import play.api.libs.json.{JsValue, Json}
import play.api.libs.ws.WSClient
import play.api.mvc.{AbstractController, ControllerComponents}

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future
import scala.concurrent.duration._

/**
  * Created by explorer on 20.05.2018.
  */
@Singleton
class Domains @Inject()(cc:ControllerComponents,
                        http: WSClient,
                        suggest: Suggestions,
                        contacts: ContactService,
                        domains: DomainService,
                        hosts: HostService,
                        system: ActorSystem
                       ) extends SecuredController(cc) {

  private implicit val registryFactoryLookup:Timeout = 5 seconds

  def authInfo(domain: String) = whenLoggedIn { implicit request =>
    for {
      user <- Users.byName(request.session("userName"))
      domOpt <- if (user.isDefined) Domains.byName(domain, user.get.id) else Future.successful(None)
    } yield {
      domOpt match {
        case Some(d) =>
          val authinfoVal: String = d.authinfo.getOrElse("BRAK")
          Ok(Json.obj("success" -> true, "domain" -> domain, "authinfo" -> authinfoVal))
        case None =>
          Ok(Json.obj("success" -> false, "msg" -> s"Domena $domain nie została znaleziona w Twoim portfolio"))
      }
    }
  }

  def transfer(domainName: String, authInfo: String) = whenLoggedIn { implicit request =>
    val dName = if (domainName.nonEmpty) domainName else request.body.get("domain_name").flatMap(_.headOption).getOrElse("")
    val aInfo = if (authInfo.nonEmpty) authInfo else request.body.get("authinfo").flatMap(_.headOption).getOrElse("")

    if (dName.isEmpty) {
      Future.successful(Ok(Json.obj("success" -> false, "msg" -> "Nie podano nazwy domeny do transferu")))
    } else if (aInfo.isEmpty) {
      Future.successful(Ok(Json.obj("success" -> false, "msg" -> "Nie podano kodu AuthInfo dla domeny")))
    } else {
      for {
        user <- Users.byName(request.session("userName"))
        transferRequested <- if (user.isDefined) {
          domains.run(
            new Command(
              "domainTransfer",
              Login(user.get.user, ""),
              new Domain(
                authinfo = Some(aInfo),
                name = dName
              ),
              raw = Json.obj("domain" -> Json.obj("name" -> dName, "authinfo" -> aInfo)),
              user.get,
              Paging(0, 0),
              new Contact(idRegistry = "", name = ""),
              new Host(name = "")
            )
          )
        } else Future.successful(Json.obj("success" -> false, "msg" -> "Użytkownik nie jest zalogowany"))
      } yield Ok(transferRequested)
    }
  }

  def bulkTransfer = whenLoggedIn { implicit request =>
    val rawList = request.body.get("domains_raw").flatMap(_.headOption).getOrElse("")
    val lines = rawList.split("[\r\n]+").map(_.trim).filter(_.nonEmpty).toList

    for {
      user <- Users.byName(request.session("userName"))
      results <- if (user.isDefined && lines.nonEmpty) {
        Future.sequence(lines.map { line =>
          val parts = line.split("[:;\\s]+", 2)
          val dName = parts(0).trim
          val aInfo = if (parts.length > 1) parts(1).trim else ""

          if (dName.isEmpty || aInfo.isEmpty) {
            Future.successful(Json.obj("domain" -> dName, "success" -> false, "msg" -> "Brak nazwy domeny lub kodu AuthInfo (format: domena.pl:kod_authinfo)"))
          } else {
            domains.run(
              new Command(
                "domainTransfer",
                Login(user.get.user, ""),
                new Domain(
                  authinfo = Some(aInfo),
                  name = dName
                ),
                raw = Json.obj("domain" -> Json.obj("name" -> dName, "authinfo" -> aInfo)),
                user.get,
                Paging(0, 0),
                new Contact(idRegistry = "", name = ""),
                new Host(name = "")
              )
            ).map(res => Json.obj("domain" -> dName, "result" -> res))
          }
        })
      } else Future.successful(List.empty[play.api.libs.json.JsObject])
    } yield Ok(Json.obj("success" -> true, "results" -> results))
  }

  def manage(domainName:String) = whenLoggedIn { implicit request =>

    Future.successful(
      Ok(views.html.client.domains.manage(domainName))
    )
  }

  def forward(domainName:String) = whenLoggedIn { implicit request =>

    if (request.body.get("ip").isDefined) {
      for {

        domain <- Domains.byName(domainName, request.session("userName"))

        user <- Users.byName(request.session("userName"))

        defaultHosts <- hosts.default(forDomain = domainName, forUser = user.get)

        isDelegated <- if (defaultHosts.sorted.mkString != List(domain.get.ns1.getOrElse(""), domain.get.ns2.getOrElse("")).sorted.mkString) {

          domains.delegateTo(domain.get, toDns = defaultHosts, asUser = request.session("userName")).map { delegationResult =>

            delegationResult is "success"
          }

        } else Future.successful(true)

        dns <- system.actorSelection(system / "dns").resolveOne

        zoneDefinition <- Future.successful(
          Zone(
            forDomain = domainName,
            A(s"$domainName.", request.body("ip").head),
            A(s"mail.$domainName.", request.body("ip").head),
            MX(s"$domainName.", s"10 mail.$domainName."),
            NS(s"$domainName.", s"${defaultHosts.head}."),
            NS(s"$domainName.", s"${defaultHosts(1)}.")
          )
        )

        ipForwarded <- if (isDelegated) {

          dns ? zoneDefinition flatMap {

            case writtenZoneDefinition:ZoneDefinition => DnsRecords.update(writtenZoneDefinition).map( saved =>

              Json.obj("success" -> true, "msg" -> "Przekierowanie zapisane poprawnie")
            )


            case dnsServiceResponse:JsValue => Future.successful(dnsServiceResponse)

            case _ => Future.successful(
              Json.obj("success" -> false, "msg" -> "Błąd: przekierowanie nie zostało ustanowione")
            )
          }

        } else Future.successful(
          Json.obj(
            "success" -> false,
            "msg" -> "Błąd wykonywania delegacji podczas przygotowania do ustanowienia przekierowania domeny"
          )
        )

      } yield ipForwarded match {

        case forwardedResponse:JsValue =>
          Ok(
            views.html.client.domains.forward(
              domain.get,
              Some(forwardedResponse),
              Some(zoneDefinition)
            )
          )

        case _ => Ok(
          views.html.client.domains.forward(
            domain.get,
            Some(Json.obj("success" -> false, "msg" -> "Błąd - nie udało się przekierować domeny")),
            None
          )
        )
      }
    } else {

      for {
        domain <- Domains.byName(domainName, request.session("userName"))

        zoneDefinition <- DnsRecords.read(forDomain = domainName)
      } yield Ok(
        views.html.client.domains.forward(
          domain.get,
          None,
          Some(zoneDefinition)
        )
      )
    }
  }

  def delegate(domainName:String) = whenLoggedIn { implicit request =>

    if (request.body.get("dns1").isDefined && request.body.get("dns2").isDefined) {

      for {

        domain <- Domains.byName(domainName, request.session("userName"))

        delegated <- domains.delegateTo(
          domain.get,
          toDns = List(request.body("dns1").head, request.body("dns2").head),
          asUser = request.session("userName")
        )

      } yield {
        if (delegated is "success") {
          domain.get.ns1 = request.body("dns1").headOption
          domain.get.ns2 = request.body("dns2").headOption
        }

        Ok(views.html.client.domains.delegate(domain.get, Some(delegated)))
      }

    } else Domains.byName(domainName, request.session("userName")).map { domain =>
      Ok(views.html.client.domains.delegate(domain.get, None))
    }
  }

  private def registerCommandName(user:User, domainName:String):Future[Option[String]] = {

    domains.run(
      new Command(
        name = "domainCheck",
        Login(user.user, ""),
        new Domain(name = domainName),
        raw = Json.obj(),
        user,
        Paging(0,0),
        new Contact(idRegistry = "", name = ""),
        new Host(name = "")
      )
    ) map { checked =>

      if ((checked \ "available_reserve").isDefined && (checked is "available_reserve")) Some("domainRegister")
      else if ((checked \ "available").isDefined && (checked is "available")) Some("domainRegisterNoCheck")
      else None
    }
  }

  private def doRegister(user:User, contact: Contact, domainName:String):Future[JsValue] = {
    for {
      registerCommand <- registerCommandName(user, domainName)

      dns <- hosts.default(forUser = user, forDomain = domainName)

      registerRsp <- if (registerCommand.isDefined) domains.run(
        new Command(
          name = registerCommand.get,
          Login(user.user, ""),
          new Domain(
            name = domainName,
            registrant = contact.idRegistry,
            ns1 = Some(dns.head),
            ns2 = dns.lift(1)
          ),
          raw = Json.obj(),
          user,
          Paging(0, 0),
          new Contact(idRegistry = "", name = ""),
          new Host(name = "")
        )
      )

      else Future.successful(Json.obj("success" -> false, "msg" -> "Domena jest niedostępna do rejestracji"))

    } yield registerRsp
  }

  def register(domainName:String, contactID:String) = whenLoggedIn { implicit request =>

    for {
      user <- Users.byName(request.session("userName"))

      contact <- contacts.availableContactFor(user.get, domainName, contactID)

      registered <- if (contact.isDefined) doRegister(user.get, contact.get, domainName)
      else Future.successful(Json.obj("success" -> false, "msg" -> "Wystąpiły problemy z tworzeniem kontaktu"))

      domain <- Domains.byName(domainName, user.get.id)

      autoRenewDisabled <- if ((registered is "success") && domain.isDefined) domains.run(
        new Command(
          name = "autoRenewDisable",
          login = Login(user.get.user, ""),
          domain.get,
          raw = Json.obj(),
          user.get,
          Paging(0, 0),
          new Contact(idRegistry = "", name = ""),
          new Host(name = "")
        )
      )
      else Future.successful(Json.obj("success" -> false, "msg" -> "Could not disable automatic renew of a domain"))

    } yield Ok(registered)
  }

  def renew(domainName:String) = whenLoggedIn { implicit request =>

    val now = Timestamp.valueOf(LocalDateTime.now())

    for {
      user <- Users.byName(request.session("userName"))
      domain <- if (user.isDefined) Domains.byName(domainName, user.get.id) else Future.successful(None)
      cmdType <- Future.successful(
        if (domain.isDefined && domain.get.dateExpire.get.before(now)) "domainReactivate" else "domainRenew"
      )

      renewed <- if (domain.isDefined) domains.run(
        new Command(
          name = cmdType,
          Login(user.get.user, ""),
          domain.get,
          raw = Json.obj(),
          user.get,
          Paging(0,0),
          new Contact(idRegistry = "", name = ""),
          new Host(name = "")
        )
      ) else Future.successful(Json.obj("success" -> false, "msg" -> s"Could not find domain $domainName"))

    } yield Ok(renewed)
  }

  def listSearch(pageNr:Int, domain:String) = whenLoggedIn { implicit request =>

    for {
      user <- Users.byName(request.session("userName"))
      contacts <- Contacts.byUsername(request.session("userName"))

      domains <- Domains.findByUser(request.session("userName"), s"%$domain%")
      suggestions <- suggest.domainsForKeywords(domain, user.get.priceList)
      domainsActive <- Domains.countActiveByUser(request.session("userName"))
      domainsExpiring <- Domains.expiringByUser(request.session("userName"))

    } yield Ok(views.html.client.domains.search(
      domain,
      domains,
      wantedDomain = suggestions.find(price => price.domain == domain),
      suggestions.filterNot(price => price.domain == domain),
      domainsActive,
      domainsExpiring,
      contacts,
      pageNr
    ))
  }

  def listActive(pageNr:Int) = whenLoggedIn { implicit request =>

    for {
      domainsActive <- Domains.activeByUser(request.session("userName"))
      domainsExpiring <- Domains.expiringByUser(request.session("userName"))
    } yield Ok(
      views.html.client.domains.active(
        domainsActive,
        domainsExpiring,
        pageNr
      )
    )
  }

  def listExpiring(pageNr:Int) = whenLoggedIn { implicit request =>

    for {
      domainsExpiring <- Domains.expiringByUser(request.session("userName"))
      domainsActive <- Domains.countActiveByUser(request.session("userName"))
    } yield Ok(
      views.html.client.domains.expiring(
        domainsActive,
        domainsExpiring,
        pageNr
      )
    )
  }

  def listReactivate(pageNr:Int) = whenLoggedIn { implicit request =>

    for {
      domainsToReactivate <- Domains.toReactivateByUser(request.session("userName"))
      domainsExpiring <- Domains.expiringByUser(request.session("userName"))
      domainsActive <- Domains.countActiveByUser(request.session("userName"))
    } yield Ok(
      views.html.client.domains.reactivate(
        domainsActive,
        domainsExpiring,
        domainsToReactivate,
        pageNr
      )
    )
  }

}
