package pl.elasticname.dialect.pl

import akka.actor.{Actor, ActorLogging, ActorSystem}
import com.google.inject.Inject
import com.typesafe.config.ConfigFactory
import pl.elasticname.dialect.pl.transport.{MockTransport, Production}
import pl.elasticname.protocol.Command
import play.api.libs.json.Json

import scala.concurrent.ExecutionContext.Implicits.global

/**
  * Created by explorer on 04.11.2017.
  */
class Registry @Inject() (
                           production: Production,
                           mock: MockTransport,
                           system: ActorSystem
                         ) extends Actor with ActorLogging {

  def registryMode: String = {
    val cfg = ConfigFactory.load()
    if (cfg.hasPath("app.registry_mode")) cfg.getString("app.registry_mode").toLowerCase
    else "mock"
  }

  def receive = {

    case cmd:Command =>
      val registrar = sender
      val mode = registryMode

      val transportFuture = mode match {
        case "mock" =>
          log.info(s"[Registry.pl] [MODE: MOCK] Przetwarzanie komendy ${cmd.name} przez EPPSimulator / MockTransport")
          mock(cmd, registrar)
        case "prod" | "ote" | _ =>
          log.info(s"[Registry.pl] [MODE: $mode] Przetwarzanie komendy ${cmd.name} przez Production transport")
          production(cmd, registrar)
      }

      transportFuture map { rsp =>
        registrar ! rsp
      } recover {
        case ex: Exception =>
          log.error(ex, s"Błąd odpowiedzi z registry.pl w trybie $mode: ${ex.getMessage}")
          registrar ! Json.obj(
            "success" -> false,
            "msg" -> s"Błąd komunikacji z rejestrem ($mode): ${ex.getMessage}"
          )
      }

    case _ => sender ! Json.obj(
      "success" -> false, "msg" -> "Execution error - command not recognized"
    )
  }

}

