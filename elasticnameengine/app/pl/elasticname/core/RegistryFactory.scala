package pl.elasticname.core

import akka.pattern.{AskTimeoutException, ask}
import akka.actor.{ActorNotFound, ActorRef, ActorSystem}
import akka.util.Timeout
import com.google.inject.{Inject, Singleton}
import play.api.libs.json.{JsValue, Json}
import pl.elasticname.protocol.Command
import pl.elasticname.core.model.{CommandBuffer, RegistryConfig}

import scala.concurrent.duration._
import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global

/**
  * Created by explorer on 02.11.2017.
  */
@Singleton
class RegistryFactory @Inject() (
                                  system: ActorSystem
                                ) {

  private implicit val registryLookup:Timeout = 25.seconds

  def run(cmd:Command):Future[JsValue] = {

    by(cmd.domain.domainTld).flatMap { registry =>

      (registry ? cmd) map {

        case rsp: JsValue => rsp

        case _ => Json.obj(
          "success" -> false,
          "msg" -> s"Execution error - response from registry ${cmd.domain.domainTld} not recognized"
        )

      }
    }.recover {
      case ex:ActorNotFound =>
        CommandBuffer.save(cmd)

        Json.obj(
          "success" -> false,
          "msg" -> s"Execution error - registry ${cmd.domain.domainTld} not found - command saved for future execution"
        )

      case ex:AskTimeoutException =>
        CommandBuffer.save(cmd)

        Json.obj(
          "success" -> false,
          "msg" -> s"Execution error - got timeout waiting for response from registry ${cmd.domain.domainTld}"
        )

      case ex:Exception =>
        CommandBuffer.save(cmd)

        Json.obj(
          "success" -> false,
          "msg" -> s"Execution error - unexpected error communicating with registry ${cmd.domain.domainTld}: ${ex.getMessage}"
        )

    }
  }

  private def by(tld:String):Future[ActorRef] = {
    system.actorSelection(system / s"registry.$tld").resolveOne()
  }
}
