package pl.elasticname.core.security

import com.google.inject.Inject
import pl.elasticname.core.model.{Domains, Users}
import pl.elasticname.protocol.Command
import play.api.Logger
import play.api.libs.json.Json
import play.api.libs.json.JsValue
import play.api.mvc.{AbstractController, ControllerComponents, Request, Result}

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

/**
  * Created by explorer on 25.10.2017.
  */
class SecuredController(cc: ControllerComponents) extends AbstractController(cc) {

  def AuthorizedApiAction(cmdType:String)(run: Command => Future[Result]) = {

    Action.async(parse.json) { implicit request =>

      Logger("core").warn(Json.stringify(request.body))

      val userName = request.body \ "user" match {
        case someUserName if someUserName.isDefined => someUserName.get.as[String]
        case _ => ""
      }

      val password = request.body \ "password" match {
        case somePassword if somePassword.isDefined => somePassword.get.as[String]
        case _ => ""
      }

      if (userName.isEmpty) Future.successful(Unauthorized(
        Json.obj(
          "success" -> false, "msg" -> "Not logged in - username is empty"
        )
      ))
      else if (password.isEmpty) Future.successful(Unauthorized(
        Json.obj(
          "success" -> false, "msg" -> "Not logged in - password and nonce are empty"
        )
      )) else {

        for {
          user <- if (password.nonEmpty) Users.byNamePwd(userName, password) else Future.successful(None)

          httpResult <- if (user.isDefined) run(Command.fromJson(cmdType, request.body, user.get))

          else Future.successful(Unauthorized(Json.obj(
          "success" -> false, "msg" -> "Not logged in - Wrong username or password"
          )))

        } yield httpResult

      }
    }
  }

  def whenLoggedIn(runWith: Request[Map[String, Seq[String]]] => Future[Result]) = {

    Action.async(parse.tolerantFormUrlEncoded) { implicit request =>

      request.session.get("userName").map { userName =>
        runWith(request).map { result =>
          result.withHeaders(
            CACHE_CONTROL -> "no-cache, no-store, must-revalidate, max-age=0",
            PRAGMA -> "no-cache",
            EXPIRES -> "0"
          )
        }
      } getOrElse Future.successful(
        Redirect("/account/login").withHeaders(
          CACHE_CONTROL -> "no-cache, no-store, must-revalidate, max-age=0",
          PRAGMA -> "no-cache",
          EXPIRES -> "0"
        )
      )
    }
  }

}
