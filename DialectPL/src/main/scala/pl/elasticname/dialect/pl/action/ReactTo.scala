package pl.elasticname.dialect.pl.action

import akka.pattern.{AskTimeoutException, ask}
import akka.actor.{ActorNotFound, ActorRef, ActorSystem}
import akka.util.Timeout
import com.google.inject.{Inject, Singleton}
import org.slf4j.LoggerFactory
import pl.elasticname.dialect.pl.transport.Production
import pl.elasticname.protocol._
import play.api.libs.json.Json

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future
import scala.concurrent.duration._
import scala.xml.{NodeSeq, XML}

/**
  * Created by explorer on 29.03.2018.
  */
@Singleton
class ReactTo @Inject() (system: ActorSystem) {

  val log = LoggerFactory.getLogger("commandlog")

  private implicit val pollProcessTimeout:Timeout = 30 seconds

  def apply(response: NodeSeq):Unit = {

    if (response \\ "pollDomainAutoRenewed" nonEmpty) {

      notifyCore(response \\ "pollDomainAutoRenewed")

    } else if ((response \\ "extreportData" \ "extreportId").nonEmpty
      && (response \\ "extreportData" \ "reportProcessingState").text == "SUCCESS") {

      system.actorSelection(system / "registry.pl").resolveOne() map { registry =>
        registry ! new Command(
          name = "GetReport",
          Login("system", ""),
          new Domain(name = (response \\ "extreportData" \ "extreportId").text),
          Json.obj("name" -> "GetReport"),
          new User(id = 0, user = "system", accessType = "root", priceList = 0, balance = 0.0f, dns = List[String](), dnsIp = List[String]()),
          paging = Paging(0, 0),
          new Contact(""),
          new Host(name = "")
        )
      }

    } else if (response \ "resData" nonEmpty) {
      val childLabel = (response \ "resData").headOption
        .flatMap(_.child.find(node => node.label != "#PCDATA"))
        .map(_.label).getOrElse("unknown")
      log.info("brak obslugi zdarzenia " + childLabel)

    } else log.info("nieznane zdarzenie poll " + response.text)

  }

  private def getCoreReference:Future[ActorRef] = system.actorSelection(system / "PollProcessing").resolveOne()

  private def notifyCore(pollEvent: NodeSeq):Unit = {
    getCoreReference.flatMap { core =>
      (core ? pollEvent).mapTo[Boolean]
    }.recover {
      case ex: ActorNotFound =>
        log.warn("PollProcessing actor not found: {}", ex.getMessage)
      case ex: AskTimeoutException =>
        log.warn("Timeout while notifying PollProcessing: {}", ex.getMessage)
      case ex: Exception =>
        log.error("Error notifying PollProcessing: {}", ex.getMessage)
    }
  }
}
