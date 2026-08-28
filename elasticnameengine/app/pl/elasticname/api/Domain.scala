package pl.elasticname.api

import java.sql.{Date, Timestamp}
import java.time.LocalDate
import java.util.{Calendar, GregorianCalendar}

import pl.elasticname.core._
import pl.elasticname.core.model.Domains
import pl.elasticname.core.security.SecuredController
import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.service.DomainService
import pl.elasticname.protocol.Command
import play.api.libs.json.{JsBoolean, JsValue, Json}
import play.api.mvc._

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.duration._

/**
  * Created by explorer on 24.11.16.
  */
@Singleton
class Domain @Inject()(
                        service: DomainService,
                        cc: ControllerComponents
                      ) extends SecuredController(cc) {

  private implicit val timeout = 5 seconds

  def info = AuthorizedApiAction("domainInfo") { implicit cmd =>
    service.run(cmd) map { info => Ok(info) }
  }

  def check = AuthorizedApiAction("domainCheck") { implicit cmd =>
    service.run(cmd) map { checked => Ok(checked) }
  }

  def registerNoCheck = AuthorizedApiAction("domainRegisterNoCheck") { implicit cmd =>
    service.run(cmd) map { registered => Ok(registered) }
  }

  def register = AuthorizedApiAction("domainRegister") { implicit cmd =>
    service.run(cmd) map { registered => Ok(registered) }
  }

  def renew = AuthorizedApiAction("domainRenew") { implicit cmd =>
    service.run(cmd) map { renewed => Ok(renewed) }
  }

  def reactivate = AuthorizedApiAction("domainReactivate") { implicit cmd =>
    service.run(cmd) map { json => Ok(json) }
  }

  def autoRenewDisable = AuthorizedApiAction("autoRenewDisable") { implicit cmd =>
    service.run(cmd)  map { json => Ok(json) }
  }

  def changeRegistrant = AuthorizedApiAction("changeRegistrant") { implicit cmd =>
    service.run(cmd) map { changed => Ok(changed) }
  }

  def delegate = AuthorizedApiAction("domainDelegate") { implicit cmd =>
    service.run(cmd) map { delegated => Ok(delegated) }
  }

}
