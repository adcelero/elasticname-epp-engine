package pl.elasticname.core.service

import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.{Executor, ValidatorFactory}
import pl.elasticname.protocol.Command
import play.api.libs.json.{JsValue, Json}

import scala.concurrent.Future

@Singleton
class RegistrarService @Inject() (execute: Executor, validate: ValidatorFactory) {

  def run(cmd:Command):Future[JsValue] = {
    val roles = cmd.name match {
      case commandName if commandName.nonEmpty => Array("root")
      case _ => Array.empty
    }

    if (roles.contains(cmd.user.accessType)) cmd.name match {
      case "RegistrarBalance" => balance(cmd)
      case "ListDomains" => listDomains(cmd)
      case command => Future.successful(Json.obj("success" -> false, "msg" -> s"No such command $command"))

    } else Future.successful(Json.obj("success" -> false, "msg" -> "Access denied - user does not have access to this API"))
  }

  private def balance(implicit cmd:Command):Future[JsValue] = {
    validate {
      case "" => execute(cmd)
      case error => Future.successful(Json.obj(
        "success" -> false, "msg" -> error
      ))
    }
  }

  private def listDomains(implicit cmd:Command):Future[JsValue] = {
    validate {
      case "" => execute(cmd)
      case error => Future.successful(Json.obj(
        "success" -> false, "msg" -> error
      ))
    }
  }
}
