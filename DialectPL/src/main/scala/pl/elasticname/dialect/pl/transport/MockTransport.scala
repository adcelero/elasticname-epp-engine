package pl.elasticname.dialect.pl.transport

import java.util.concurrent.TimeoutException
import akka.actor.ActorRef
import com.google.inject.{Inject, Singleton}
import org.slf4j.{Logger, LoggerFactory}
import pl.elasticname.dialect.pl.action.Read
import pl.elasticname.dialect.pl.mock.EPPSimulator
import pl.elasticname.protocol.Command
import play.api.libs.json.JsValue

import scala.concurrent.Future

/**
  * Warstwa transportowa dla wbudowanego symulatora EPP.
  * Zapewnia 100% odizolowane, szybkie i bezsieciowe przetwarzanie komend EPP w trybie MOCK/TEST.
  */
@Singleton
class MockTransport @Inject() () {

  val log: Logger = LoggerFactory.getLogger("commandlog")

  def apply(cmd: Command, registrar: ActorRef): Future[JsValue] = {
    log.info("-> [MOCK EPP REQUEST] cmd={}, domain={}, user={}", cmd.name, cmd.domain.name, if (cmd.user != null) cmd.user.user else "anon")

    if (EPPSimulator.isTimeout(cmd)) {
      log.warn("<- [MOCK EPP SIMULATION] Symulacja przekroczenia limitu czasu (TimeoutException) dla domeny {}", cmd.domain.name)
      Future.failed(new TimeoutException(s"Symulowany błąd timeout EPP dla domeny ${cmd.domain.name}"))
    } else {
      val xmlResponse = EPPSimulator.generateResponse(cmd)
      log.info("<- [MOCK EPP RESPONSE] {}", xmlResponse)
      val jsonResult = Read(xmlResponse)
      Future.successful(jsonResult)
    }
  }
}
