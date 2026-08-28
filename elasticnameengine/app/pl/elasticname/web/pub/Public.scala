package pl.elasticname.web.pub

import javax.inject.Inject
import play.api.Environment
import play.api.mvc.{AbstractController, ControllerComponents}

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

class Public @Inject()(
                         environment: Environment,
                         cc:ControllerComponents
                       ) extends AbstractController(cc) {

  def resource(file:String) = Action { implicit request =>

    val uploadedFile = environment.getFile(s"public/$file")

    if (uploadedFile.exists()) Ok.sendFile(uploadedFile)
    else NotFound(s"Nie można znaleźć pliku public/$file")
  }
}
