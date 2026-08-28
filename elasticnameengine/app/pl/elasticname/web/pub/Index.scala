package pl.elasticname.web.pub

import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.model.Pricelist
import pl.elasticname.core.service.DroplistService
import play.api.libs.json.Json
import play.api.mvc.{AbstractController, ControllerComponents, MessagesAbstractController, MessagesControllerComponents}

import scala.concurrent.ExecutionContext.Implicits.global

/**
  * Created by explorer on 25.04.2018.
  */
@Singleton
class Index @Inject() (
  cc: MessagesControllerComponents,
  droplistService: DroplistService
) extends MessagesAbstractController(cc) {

  def index = Action(parse.tolerantText) { implicit request => Ok(views.html.pub.index()(request.session, request.messages)) }

  def termsOfUse = Action { implicit request => Ok(views.html.pub.termsofuse()(request.session, request.messages)) }

  def parking = Action { implicit request => Ok(views.html.pub.parking()(request.session, request.messages)) }

  def prices = Action.async(parse.tolerantText) { implicit request =>
    Pricelist.pricesPerTypes(2).map( pricesPerType =>  Ok(views.html.pub.prices(pricesPerType)(request.session, request.messages)) )
  }

  def perelki(category: String) = Action.async { implicit request =>
    droplistService.getDroplist(category).map { snapshot =>
      val filteredDomains = category.toLowerCase match {
        case "short" => snapshot.domains.filter(_.isShort)
        case "tech" => snapshot.domains.filter(_.isTechAi)
        case "ecommerce" => snapshot.domains.filter(_.isEcommerce)
        case _ => snapshot.domains
      }
      Ok(views.html.pub.perelki(filteredDomains, snapshot.deleteDate, category, snapshot.totalScanned)(request.session, request.messages))
    }
  }

  def apiPerelki(category: String) = Action.async { implicit request =>
    droplistService.getDroplist(category).map { snapshot =>
      val filteredDomains = category.toLowerCase match {
        case "short" => snapshot.domains.filter(_.isShort)
        case "tech" => snapshot.domains.filter(_.isTechAi)
        case "ecommerce" => snapshot.domains.filter(_.isEcommerce)
        case _ => snapshot.domains
      }
      Ok(Json.obj(
        "success" -> true,
        "deleteDate" -> snapshot.deleteDate,
        "totalScanned" -> snapshot.totalScanned,
        "category" -> category,
        "count" -> filteredDomains.size,
        "domains" -> filteredDomains
      ))
    }
  }

  def redirectTo(url: String) = Action { implicit request =>
    Redirect(url, SEE_OTHER)
  }
}

