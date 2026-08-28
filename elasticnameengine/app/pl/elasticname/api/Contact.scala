package pl.elasticname.api

import akka.util.Timeout
import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.security.SecuredController
import play.api.mvc.ControllerComponents

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.duration._

/**
  * Created by explorer on 19.02.2018.
  */
@Singleton
class Contact @Inject()(service:pl.elasticname.core.service.ContactService, cc: ControllerComponents) extends SecuredController(cc) {

  private implicit val timeout:Timeout = 5 seconds

  def create = AuthorizedApiAction("contactCreate") { implicit cmd =>
    service.run(cmd) map { created => Ok(created) }
  }

  def delete = AuthorizedApiAction("contactDelete") { implicit cmd =>
    service.run(cmd) map { deleted => Ok(deleted) }
  }

  def info = AuthorizedApiAction("contactInfo") { implicit cmd =>
    service.run(cmd) map { info => Ok(info) }
  }
}
