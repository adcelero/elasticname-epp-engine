package pl.elasticname.api

import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.security.SecuredController
import pl.elasticname.core.service.RegistrarService
import play.api.libs.json.Json
import play.api.mvc.ControllerComponents

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

/**
  * Created by explorer on 06.02.2018.
  */
@Singleton
class Registrar @Inject()(service:RegistrarService, cc: ControllerComponents) extends SecuredController(cc) {

  def balance = AuthorizedApiAction("RegistrarBalance") { implicit cmd =>
    service.run(cmd) map {amount => Ok(amount) }
  }

  def listDomains = AuthorizedApiAction("ListDomains") { implicit cmd =>
    service.run(cmd) map {list => Ok(list) }
  }
}
