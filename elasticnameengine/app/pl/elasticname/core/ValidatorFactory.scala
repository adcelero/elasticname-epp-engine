package pl.elasticname.core

import java.util.Date

import akka.pattern.ask
import akka.actor.{ActorNotFound, ActorRef, ActorSelection, ActorSystem}
import akka.util.Timeout
import com.google.inject.{Inject, Singleton}
import play.api.libs.json.{JsLookupResult, JsObject, JsValue, Json}
import play.api.mvc.Result
import pl.elasticname.protocol.Command

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.duration._
import scala.concurrent.Future

/**
  * Created by explorer on 21.12.16.
  */
@Singleton
class ValidatorFactory @Inject()(system: ActorSystem) {

  private implicit val timeout:Timeout = 5 seconds


  def apply(respond: String => Future[JsValue])(implicit cmd: Command): Future[JsValue] = {

    val allowedCommands = List(
      "domainCheck", "domainInfo", "domainRegister", "domainRegisterNoCheck", "domainBook", "domainRenew", "domainReactivate",
      "domainDelegate", "domainTransfer",

      "autoRenewDisable", "changeRegistrant",

      "contactCreate", "contactDelete", "contactInfo",

      "hostCreate", "hostInfo", "hostUpdate",

      "RegistrarBalance", "ListDomains"
    )

    if (cmd.name.isEmpty) respond("Command should have its command\type")
    else if (allowedCommands.contains(cmd.name)) validate(cmd) flatMap (response => respond(response))
    else respond(s"No such command: ${cmd.name}")
  }

  private def validate(cmd: Command): Future[String] = {
    validatorFor(cmd.domain.domainTld) flatMap { validator =>

      (validator ? cmd) map {
        case errMsg: String if errMsg nonEmpty => errMsg
        case errMsg: String if errMsg isEmpty => ""
        case _ => "Could not understand message from validator"
      }
    } recover {
      case ex:ActorNotFound => s"Validator not available for such a domain: ${cmd.domain.domainTld}"
    }
  }

  private def validatorFor(domainTld: String): Future[ActorRef] = {
    system.actorSelection(system / s"validator.$domainTld").resolveOne()
  }

}
