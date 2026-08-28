package pl.elasticname.core.service

import java.sql.Timestamp
import java.util.Date

import akka.actor.ActorSystem
import akka.pattern.ask
import akka.util.Timeout
import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.model.Hosts
import pl.elasticname.core.{Executor, ValidatorFactory}
import pl.elasticname.protocol._
import pl.elasticname.protocol.syntax.JsExpressions._
import play.api.libs.json.{JsValue, Json}

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.duration._

@Singleton
class HostService @Inject() (execute: Executor, validate: ValidatorFactory, system: ActorSystem) {

  private implicit val timeout:Timeout = 5 seconds

  def asHosts(hostNames:List[String], hostAddresses: List[String]):List[Host] = {
    val hosts = for (hostIdx <- hostNames.indices) yield new Host(name = hostNames(hostIdx), address = hostAddresses(hostIdx))

    hosts.toList
  }

  def default(forDomain:String, forUser: User):Future[List[String]] = {

    val defaultHosts = if (forUser.dns.nonEmpty) Future.successful(asHosts(forUser.dns, forUser.dnsIp))

    else for {

      configFactory <- system.actorSelection(system / "registry.config").resolveOne()

      registryConfig <- (configFactory ? new Domain(name = forDomain).domainTld).map {
        case config:RegistryParams => Some(config)
        case _ => None
      }

    } yield if (registryConfig.isDefined) asHosts(registryConfig.get.defaultDns, registryConfig.get.defaultDnsIp)
    else List[Host]()

    for {
      hosts <- defaultHosts

      preparedHosts <- Future.sequence(

        hosts.map { host =>

          Hosts.byName(host.name).flatMap {
            case dbHost if dbHost.isDefined => Future.successful(dbHost.get.name)

            case _ => run(
              new Command(
                "hostCreate",
                Login(forUser.user, ""),
                new Domain(name = forDomain),
                Json.obj(),
                forUser,
                Paging(0,0),
                new Contact(idRegistry = ""),
                host
              )
            ).map(created => host.name)
          }

        }
      )

    } yield preparedHosts

  }


  def run(cmd:Command):Future[JsValue] = {
    val roles = cmd.name match {
      case "hostCreate" => Array("root", "DomainCloudAPI")
      case "hostInfo" => Array("root")
      case "hostUpdate" => Array("root")
    }

    if (roles.contains(cmd.user.accessType)) cmd.name match {
      case "hostCreate" => create(cmd)
      case "hostInfo" => info(cmd)
      case "hostUpdate" => update(cmd)
    }
    else Future.successful(Json.obj("success" -> false, "msg" -> "Access denied - user does not have access to this API"))
  }

  private def update(implicit cmd:Command):Future[JsValue] = {
    validate {

      case "" => execute(cmd).flatMap { updated =>

        if (updated is "success") {

          Hosts.updateByName(cmd.host.name, cmd.host.address).map(saved => updated)

        } else Future.successful(updated)
      }

      case error => Future.successful(Json.obj("success" -> false, "msg" -> error))
    }
  }

  private def create(implicit cmd:Command):Future[JsValue] = {
    validate {

      case "" => execute(cmd).flatMap { created =>

        if ( (created is "success") && (created \ "createDate").isDefined) {

          Hosts.saveFrom(
            cmd,
            Timestamp.valueOf((created \ "createDate").get.as[String])
          ).map(saved => created)

        } else Future.successful(created)
      }


      case error => Future.successful(Json.obj("success" -> false, "msg" -> error))
    }
  }

  private def info(implicit cmd:Command):Future[JsValue] = {
    validate {

      case "" => execute(cmd)

      case error => Future.successful(Json.obj("success" -> false, "msg" -> error))

    }
  }
}
