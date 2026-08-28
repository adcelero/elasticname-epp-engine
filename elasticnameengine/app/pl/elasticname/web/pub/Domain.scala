package pl.elasticname.web.pub

import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.model.Suggestions
import play.api.mvc.{AbstractController, ControllerComponents, MessagesAbstractController, MessagesControllerComponents}
import play.libs.ws.WSClient

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

/**
  * Created by explorer on 25.04.2018.
  */
@Singleton
class Domain @Inject()(cc:MessagesControllerComponents, suggest: Suggestions, domainService: pl.elasticname.core.service.DomainService) extends MessagesAbstractController(cc) {

  def search = Action.async(parse.tolerantFormUrlEncoded) { implicit request =>

    if (!request.body.contains("domain_name")) Future.successful(Redirect("/"))

    else suggest.domainsForKeywords(
      request.body("domain_name").head,
      request.session.get("priceList").getOrElse("2").toInt
    ) map { domains =>
      Ok(
        views.html.pub.domain.search(
          domainName = request.body("domain_name").head,
          domainSuggestions = domains
        )(request.session, request.messages)
      )
    }
  }

  def checkJson = Action.async(parse.json) { implicit request =>
    val rawDomain = (request.body \ "domain").asOpt[String].getOrElse("").trim.toLowerCase
    val domainPattern = """^[a-zA-Z0-9\u00a1-\uffff\-]+(\.[a-zA-Z0-9\u00a1-\uffff\-]+)+$""".r

    if (rawDomain.isEmpty) {
      Future.successful(BadRequest(play.api.libs.json.Json.obj(
        "success" -> false,
        "available" -> false,
        "msg" -> "missing domain"
      )))
    } else if (rawDomain.length > 253 || !domainPattern.pattern.matcher(rawDomain).matches()) {
      Future.successful(BadRequest(play.api.libs.json.Json.obj(
        "success" -> false,
        "available" -> false,
        "msg" -> "Wprowadź prawidłową nazwę domeny"
      )))
    } else {
      (for {
        existingOpt <- pl.elasticname.core.model.Domains.byName(rawDomain)
        result <- existingOpt match {
          case Some(_) =>
            Future.successful(Ok(play.api.libs.json.Json.obj(
              "success" -> true,
              "domain" -> rawDomain,
              "available" -> false
            )))
          case None =>
            pl.elasticname.core.model.Users.byName("system").flatMap {
              case Some(sysUser) =>
                try {
                  val cmdJson = play.api.libs.json.Json.obj("domain" -> play.api.libs.json.Json.obj("name" -> rawDomain))
                  val cmd = pl.elasticname.protocol.Command.fromJson("domainCheck", cmdJson, sysUser)
                  domainService.run(cmd).map { checked =>
                    if ((checked \ "success").asOpt[Boolean].contains(false)) {
                      Ok(play.api.libs.json.Json.obj(
                        "success" -> false,
                        "available" -> false,
                        "msg" -> "Rejestr domen jest chwilowo niedostępny. Spróbuj ponownie za chwilę."
                      ))
                    } else {
                      Ok(checked)
                    }
                  }.recover {
                    case _: Throwable =>
                      Ok(play.api.libs.json.Json.obj(
                        "success" -> false,
                        "available" -> false,
                        "msg" -> "Rejestr domen jest chwilowo niedostępny. Spróbuj ponownie za chwilę."
                      ))
                  }
                } catch {
                  case _: Throwable =>
                    Future.successful(Ok(play.api.libs.json.Json.obj(
                      "success" -> false,
                      "available" -> false,
                      "msg" -> "Rejestr domen jest chwilowo niedostępny. Spróbuj ponownie za chwilę."
                    )))
                }
              case None =>
                Future.successful(Ok(play.api.libs.json.Json.obj(
                  "success" -> false,
                  "available" -> false,
                  "msg" -> "Rejestr domen jest chwilowo niedostępny. Spróbuj ponownie za chwilę."
                )))
            }
        }
      } yield result).recover {
        case _: Throwable =>
          Ok(play.api.libs.json.Json.obj(
            "success" -> false,
            "available" -> false,
            "msg" -> "Rejestr domen jest chwilowo niedostępny. Spróbuj ponownie za chwilę."
          ))
      }
    }
  }

}
