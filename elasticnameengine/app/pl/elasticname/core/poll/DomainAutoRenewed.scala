package pl.elasticname.core.poll

import java.sql.Timestamp
import java.time.LocalDateTime

import pl.elasticname.core.model.Domains
import pl.elasticname.protocol.Domain
import play.api.Logger

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global
import scala.xml.NodeSeq

/**
  * Created by explorer on 01.04.2018.
  */
object DomainAutoRenewed {

  def apply(pollAutoRenewed: NodeSeq):Future[Boolean] = {
    val domainName = (pollAutoRenewed \ "name").text.trim

    if (domainName.isEmpty) {
      Logger("core").warn(s"DomainAutoRenewed: brak nazwy domeny w komunikacie poll: $pollAutoRenewed")
      Future.successful(false)
    } else {
      Domains.byName(domainName).flatMap {
        case Some(domain) =>
          val newExpireDate = domain.dateExpire match {
            case Some(exp) => Timestamp.valueOf(exp.toLocalDateTime.plusYears(1))
            case None => Timestamp.valueOf(LocalDateTime.now().plusYears(1))
          }
          Logger("core").info(s"DomainAutoRenewed: domena $domainName została automatycznie odnowiona. Nowa data wygaśnięcia: $newExpireDate")
          Domains.setExpireDate(domainName, newExpireDate).map { success =>
            if (success) {
              Logger("core").info(s"DomainAutoRenewed: zaktualizowano date_expire dla $domainName")
            } else {
              Logger("core").warn(s"DomainAutoRenewed: nie udało się zaktualizować date_expire dla $domainName (0 wierszy zmodyfikowanych)")
            }
            success
          }.recover {
            case ex: Exception =>
              Logger("core").error(s"DomainAutoRenewed: błąd bazy danych przy aktualizacji $domainName: ${ex.getMessage}", ex)
              false
          }

        case None =>
          Logger("core").warn(s"DomainAutoRenewed: nie odnaleziono domeny $domainName w bazie danych (tabela domains)")
          Future.successful(false)
      }.recover {
        case ex: Exception =>
          Logger("core").error(s"DomainAutoRenewed: błąd pobierania domeny $domainName: ${ex.getMessage}", ex)
          false
      }
    }
  }
}
