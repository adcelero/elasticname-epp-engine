package pl.elasticname.core.poll

import akka.actor.{Actor, ActorLogging}
import com.google.inject.Singleton

import scala.concurrent.ExecutionContext.Implicits.global
import scala.xml.NodeSeq

/**
  * Created by explorer on 01.04.2018.
  */
@Singleton
class PollProcessing extends Actor with ActorLogging {

  override def receive: Receive = {
    case poll: NodeSeq =>
      val dialect = sender()
      DomainAutoRenewed(poll).map { processed =>
        dialect ! processed
      }.recover {
        case ex: Exception =>
          log.error(ex, s"Błąd podczas przetwarzania zdarzenia poll: ${ex.getMessage}")
          dialect ! false
      }

    case unknown =>
      log.warning(s"Nieobsługiwany komunikat w PollProcessing: $unknown")
      sender() ! false
  }
}
