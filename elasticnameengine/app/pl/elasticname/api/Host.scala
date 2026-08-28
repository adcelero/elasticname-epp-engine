package pl.elasticname.api

import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.security.SecuredController
import pl.elasticname.core.service.HostService
import play.api.mvc.ControllerComponents

import scala.concurrent.ExecutionContext.Implicits.global

@Singleton
class Host @Inject() (service:HostService, cc: ControllerComponents) extends SecuredController(cc) {

  def create = AuthorizedApiAction("hostCreate") { implicit cmd =>
    service.run(cmd) map (created => Ok(created))
  }

  def info = AuthorizedApiAction("hostInfo") { implicit cmd =>
    service.run(cmd) map (info => Ok(info))
  }

  def update = AuthorizedApiAction("hostUpdate") { implicit cmd =>
    service.run(cmd) map {update => Ok(update)}
  }

}
