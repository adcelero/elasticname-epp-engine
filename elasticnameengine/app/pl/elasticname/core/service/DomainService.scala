package pl.elasticname.core.service

import java.sql.Timestamp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.model.{Contacts, Domains, Users}
import pl.elasticname.core.{Executor, ValidatorFactory}
import pl.elasticname.protocol._
import pl.elasticname.protocol.syntax.JsExpressions._
import play.api.libs.json.{JsBoolean, JsValue, Json}

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global

@Singleton
class DomainService @Inject() (execute: Executor, validate: ValidatorFactory) {

  def delegateTo(domain:Domain, toDns:List[String], asUser: String):Future[JsValue] = {

    Users.byName(asUser).flatMap { user =>

      if (user.isDefined) run(new Command(
        name = "domainDelegate",
        Login(user.get.user, ""),
        new Domain(
          name = domain.name,
          ns1 = toDns.headOption,
          ns2 = if (toDns.size > 1) Some(toDns(1)) else None,
          oldNs1 = domain.ns1,
          oldNs2 = domain.ns2
        ),
        Json.obj(),
        user.get,
        Paging(0, 0),
        new Contact(idRegistry = ""),
        new Host(name = "")
      ))

      else Future.successful(Json.obj("success" -> false, "msg" -> "Could not find the user"))

    }

  }

  def run(cmd:Command):Future[JsValue] = {
    val roles = cmd.name match {
      case "domainInfo" => Array("root", "DomainCloudAPI")
      case "domainCheck" => Array("root", "DomainCloudAPI", "web")

      case "domainBook" => Array("root", "DomainCloudAPI")
      case "domainRegisterNoCheck" => Array("root", "DomainCloudAPI", "web")
      case "domainRegister" => Array("root", "DomainCloudAPI", "web")
      case "domainTransfer" => Array("root", "DomainCloudAPI", "web")
      case "domainRenew" => Array("root", "DomainCloudAPI", "web")
      case "domainReactivate" => Array("root", "DomainCloudAPI", "web")

      case "autoRenewDisable" => Array("root")
      case "changeRegistrant" => Array("root")
      case "domainDelegate" => Array("root", "DomainCloudAPI", "web")
      case _ => Array.empty
    }

    if (roles.contains(cmd.user.accessType)) cmd.name match {
      case "domainInfo" => info(cmd)
      case "domainCheck" => check(cmd)

      case "domainBook" => book(cmd)
      case "domainRegisterNoCheck" => registerNoCheck(cmd)
      case "domainRegister" => register(cmd)
      case "domainTransfer" => transfer(cmd)
      case "domainRenew" => renew(cmd)
      case "domainReactivate" => reactivate(cmd)

      case "autoRenewDisable" => autoRenewDisable(cmd)
      case "changeRegistrant" => changeRegistrant(cmd)
      case "domainDelegate" => delegate(cmd)

    } else Future.successful(Json.obj("success" -> false, "msg" -> "Access denied - user does not have access to this API"))

  }

  private def transfer(implicit cmd:Command):Future[JsValue] = {
    validate {
      case "" =>
        cmd.domain.clientID = Some("software")
        execute(cmd) flatMap { transferred =>
          if (transferred is "success") {
            val now = new Timestamp(System.currentTimeMillis())
            cmd.domain.dateTransfered = Some(now)
            if (cmd.domain.dateCreated.isEmpty) {
              cmd.domain.dateCreated = Some(now)
            }
            if (cmd.domain.dateExpire.isEmpty) {
              val exDateStr = (transferred \ "exDate").asOpt[String]
              if (exDateStr.isDefined && exDateStr.get.nonEmpty) {
                try {
                  cmd.domain.dateExpire = Some(Timestamp.valueOf(LocalDateTime.parse(exDateStr.get, DateTimeFormatter.ISO_DATE_TIME)))
                } catch {
                  case _: Exception =>
                    try {
                      cmd.domain.dateExpire = Some(Timestamp.valueOf(exDateStr.get + " 00:00:00"))
                    } catch {
                      case _: Exception =>
                        cmd.domain.dateExpire = Some(new Timestamp(System.currentTimeMillis() + 365L * 24 * 3600 * 1000))
                    }
                }
              } else {
                cmd.domain.dateExpire = Some(new Timestamp(System.currentTimeMillis() + 365L * 24 * 3600 * 1000))
              }
            }
            if (cmd.domain.ns1.isEmpty) {
              cmd.domain.ns1 = Some("ns1.adcelero.pl")
              cmd.domain.ns2 = Some("ns2.adcelero.pl")
            }
            cmd.domain.book = Some(false)

            for {
              contacts <- if (cmd.domain.registrant.isEmpty && cmd.user != null) Contacts.byUsername(cmd.user.user) else Future.successful(Nil)
              _ = if (contacts.nonEmpty && cmd.domain.registrant.isEmpty) {
                cmd.domain.registrant = contacts.head.idRegistry
              }
              existing <- Domains.byName(cmd.domain.name)
              retired <- if (existing.isDefined) Domains.retire(cmd.domain.name) else Future.successful(true)
              saved <- if (retired) Domains.save(cmd.domain) else Future.successful(false)
            } yield transferred
          } else Future.successful(transferred)
        }

      case error => Future.successful(Json.obj(
        "success" -> false, "msg" -> error
      ))
    }
  }

  private def book(implicit cmd:Command):Future[JsValue] = {
    validate {
      case "" =>
        execute(new Command(
          "domainCheck",
          login = cmd.login,
          domain = cmd.domain,
          raw = cmd.raw,
          user = cmd.user,
          paging = cmd.paging,
          contact = cmd.contact,
          host = cmd.host
        )) flatMap { check =>

          cmd.domain.book = Some(true)
          cmd.domain.authinfo = Some(cmd.domain.generateAuthinfo())

          if ((check \ "available").isDefined && (check \ "available").get.as[Boolean]) {

            execute(cmd) flatMap { booked =>

              if (booked is "success") {

                cmd.domain.dateCreated = Some(Timestamp.valueOf((booked \ "createDate").get.as[String]))
                cmd.domain.dateExpire = Some(Timestamp.valueOf((booked \ "expireDate").get.as[String]))
                cmd.domain.clientID = Some("software")

                Domains.save(cmd.domain) map { saved => booked }

              } else Future.successful(booked)

            }
          } else Future.successful(check)

        }

      case error => Future.successful(Json.obj(
        "success" -> false, "msg" -> error
      ))
    }
  }

  private def registerNoCheck(implicit cmd:Command):Future[JsValue] = {
    validate {
      case "" =>

        cmd.domain.book = Some(false)
        cmd.domain.authinfo = Some(cmd.domain.generateAuthinfo())
        cmd.domain.clientID = Some("software")

        execute(cmd) flatMap { registered =>

          if (registered is "success") {

            cmd.domain.dateCreated = Some(Timestamp.valueOf((registered \ "createDate").get.as[String]))
            cmd.domain.dateExpire = Some(Timestamp.valueOf((registered \ "expireDate").get.as[String]))

            for {
              domain <- Domains.byName(cmd.domain.name)

              retired <- if (domain.isDefined) Domains.retire(cmd.domain.name) else Future.successful(true)

              saved <- if (retired) Domains.save(cmd.domain) else Future.successful(false)

            } yield registered

          } else Future.successful(registered)
        }

      case error => Future.successful(Json.obj(
        "success" -> false, "msg" -> error
      ))
    }
  }

  private def register(implicit cmd:Command):Future[JsValue] = {
    validate {
      case "" =>
        execute(new Command(
          name = "domainCheck",
          login = cmd.login,
          domain = cmd.domain,
          raw = cmd.raw,
          user = cmd.user,
          paging = cmd.paging,
          contact = cmd.contact,
          host = cmd.host
        )) flatMap { check =>

          cmd.domain.book = Some(false)
          cmd.domain.authinfo = Some(cmd.domain.generateAuthinfo())
          cmd.domain.clientID = Some("software")

          if ((check \ "available").getOrElse(JsBoolean(false)).as[Boolean]) execute(cmd) map { registered =>

            if (registered is "success") {
              cmd.domain.dateCreated = Some(
                Timestamp.valueOf(LocalDateTime.parse( (registered \ "createDate").get.as[String], DateTimeFormatter.ISO_DATE_TIME))
              )
              cmd.domain.dateExpire = Some(
                Timestamp.valueOf(LocalDateTime.parse( (registered \ "expireDate").get.as[String], DateTimeFormatter.ISO_DATE_TIME))
              )

              Domains.save(cmd.domain)
            }

            registered
          } else Future.successful(check)

        }


      case error => Future.successful(Json.obj(
        "success" -> false, "msg" -> error
      ))
    }
  }

  private def renew(implicit cmd:Command):Future[JsValue] = {
    Domains.byName(cmd.domain.name, cmd.user.id) flatMap {

      case domain if domain.isDefined =>

        Domains.fillIn(cmd) flatMap { implicit cmd =>
          validate {
            case "" => execute(cmd) map (execResult => {

              if (execResult is "success") {

                Domains.setExpireDate(
                  cmd.domain.name,
                  Timestamp.valueOf(cmd.domain.dateExpire.get.toLocalDateTime.plusYears(1))
                )
              }

              execResult
            })

            case error => Future.successful(Json.obj(
              "success" -> false, "msg" -> error
            ))
          }

        }

      case _ => Future.successful(Json.obj("success" -> false, "msg" -> s"Cannot find ${cmd.domain.name} in Your portfolio"))

    }
  }

  private def reactivate(implicit cmd:Command):Future[JsValue] = {
    Domains.byName(cmd.domain.name, cmd.user.id) flatMap {

      case domain if domain.isDefined =>

        Domains.fillIn(cmd) flatMap { implicit cmd =>
          validate {
            case "" => execute(cmd) map (execResult => {

              if (execResult is "success") {

                Domains.setExpireDate(
                  cmd.domain.name,
                  Timestamp.valueOf(cmd.domain.dateExpire.get.toLocalDateTime.plusYears(1))
                )
              }

              execResult
            })

            case error => Future.successful(Json.obj(
              "success" -> false, "msg" -> error
            ))
          }

        }

      case _ => Future.successful(Json.obj("success" -> false, "msg" -> s"Cannot find ${cmd.domain.name} in Your portfolio"))

    }
  }

  private def autoRenewDisable(implicit cmd:Command):Future[JsValue] = {
    validate {

      case "" => execute(cmd) flatMap { result =>

        if (result is "success") Domains.setStatus(cmd.domain.name, "clientRenewProhibited") map ( saved => result )
        else Future.successful(result)
      }

      case error => Future.successful(Json.obj(
        "success" -> false, "msg" -> error
      ))

    }
  }

  private def changeRegistrant(implicit cmd:Command):Future[JsValue] = {
    for {
      domain <- Domains.byName(cmd.domain.name)

      changeResponse <-
        //nie znaleziono domeny
        if (domain.isEmpty) {
          Future.successful(Json.obj("success" -> false, "msg" -> s"Nie znaleziono domeny o nazwie ${cmd.domain.name}"))

          //domena jest w bazie ale rejestrant jest ten sam co w komendzie
        } else if (domain.isDefined && domain.get.registrant == cmd.domain.registrant) {
          Future.successful(Json.obj("success" -> false, "msg" -> "Wskazany podmiot juz jest abonentem podanej domeny"))

        } else {
          validate {

            case "" => execute(cmd) flatMap { result =>

              if (result is "success") {
                Domains.updateRegistrant(cmd.domain.name, cmd.domain.registrant) map (saved => result)
              }
              else Future.successful(result)
            }

            case error => Future.successful(Json.obj("success" -> false, "msg" -> error))

          }

        }

    } yield changeResponse
  }

  private def delegate(implicit cmd:Command):Future[JsValue] = {
    for {
      domain <- Domains.byName(cmd.domain.name)

      changeResponse <- if (domain.isEmpty) {
        Future.successful(Json.obj("success" -> false, "msg" -> s"Nie znaleziono domeny o nazwie ${cmd.domain.name}"))

      } else {

        validate {

          case "" => execute(cmd) flatMap { result =>

            if (result is "success") {
              Domains.updateDns(cmd.domain.name, cmd.domain.ns1.get, cmd.domain.ns2.get) map (saved => result)

            } else Future.successful(result)
          }

          case error => Future.successful(Json.obj("success" -> false, "msg" -> error))

        }

      }

    } yield changeResponse
  }

  private def check(implicit cmd:Command):Future[JsValue] = {
    validate {
      case "" => execute(cmd)
      case error => Future.successful(Json.obj(
        "success" -> false, "msg" -> error
      ))
    }
  }

  private def info(implicit cmd:Command):Future[JsValue] = {
    Domains.byName(cmd.domain.name, cmd.user.id) flatMap {

      case domain if domain.isDefined =>

        validate {
          case "" => execute(cmd)

          case error  => Future.successful(Json.obj(
            "success" -> false, "msg" -> error
          ))
        }

      case _ => Future.successful(Json.obj("success" -> false, "msg" -> s"Cannot find ${cmd.domain.name} in Your portfolio"))
    }
  }
}
