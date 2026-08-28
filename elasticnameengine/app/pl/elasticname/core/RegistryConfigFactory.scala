package pl.elasticname.core

import akka.actor.{Actor, ActorLogging}
import akka.actor.Actor.Receive
import pl.elasticname.core.model.RegistryConfig
import pl.elasticname.protocol.RegistryParams

import scala.concurrent.ExecutionContext.Implicits.global

/**
  * Created by explorer on 13.11.2017.
  */
class RegistryConfigFactory extends Actor with ActorLogging {

  override def receive = {

    case tld:String =>
      val mode = RegistryConfig.currentMode
      log.debug(s"zadanie konfiguracji polaczenia z rejestrem domeny $tld (mode=$mode)")
      val registry = sender
      RegistryConfig.byTld(tld, mode) map { config => registry ! config }

    case (tld:String, mode:String) =>
      log.debug(s"zadanie konfiguracji polaczenia z rejestrem domeny $tld (explicit mode=$mode)")
      val registry = sender
      RegistryConfig.byTld(tld, mode) map { config => registry ! config }

    case config:RegistryParams => RegistryConfig savePasswordFrom config

    case _ =>
  }
}
