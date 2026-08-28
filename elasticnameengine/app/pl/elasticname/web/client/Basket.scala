package pl.elasticname.web.client

import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.model.{Pricelist, Users}
import play.api.mvc.{AbstractController, Action, ControllerComponents}
import pl.elasticname.core.money.PayPal
import play.api.Configuration
import play.api.mvc.{AbstractController, ControllerComponents}

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global

@Singleton
class Basket @Inject()(paypal:PayPal, cc:ControllerComponents) extends AbstractController(cc) {

  def transferDomain = basketView("Przenieś domenę", "domainTransfer")

  def registerDomain = basketView("Zarejestruj domenę", "domainRegister")

  def renewDomain = basketView("Przedłuż domenę", "domainRenew")

  def reactivateDomain = basketView("Odzyskaj domenę", "domainReactivate")

  def basketView(title:String, cmdType:String) = Action.async(parse.tolerantFormUrlEncoded) { implicit request =>

    request.session.get("userName").map { userName =>

      val domainName = {
        if (request.body.contains("domain_name")) request.body("domain_name").head
        else if (request.session.get("domain_name").isDefined && !request.session.get("domain_name").get.isEmpty) request.session.get("domain_name").get
        else ""
      }

      val urlPaySaldo = cmdType match {
        case "domainRenew" => "/domains/renew"
        case "domainRegister" => "/domains/register"
        case "domainReactivate" => "/domains/renew"
        case "domainTransfer" => "/domains/transfer"
        case _ => ""
      }

      for {
        user <- Users.byName(userName)
        somePrice <- if (domainName.nonEmpty) {
          Pricelist.forDomain(domainName, cmdType, request.session.get("priceList").get.toInt)
        } else Future.successful(None)

      } yield (somePrice match {

        case price if price.isDefined => Ok(views.html.client.basket.basket_view(
          domainName, request.body.getOrElse("contact", Seq("")).headOption, somePrice, user.get, title, urlPaySaldo, cmdType, paypal
        )).withSession(request.session + ("domain_name" -> domainName))

        case _ => Ok(views.html.client.basket.basket_view(
          "", None, None, user.get, title, "", cmdType, paypal
        )).withSession(request.session + ("domain_name" -> domainName))
      }).withHeaders(
        CACHE_CONTROL -> "no-cache, no-store, must-revalidate, max-age=0",
        PRAGMA -> "no-cache",
        EXPIRES -> "0"
      )

    } getOrElse {

      Future.successful(
        (if (request.body.contains("domain_name")) {
          Redirect("/account/create-login").withSession(request.session + ("domain_name" -> request.body("domain_name").head))
        } else Redirect("/account/create-login")).withHeaders(
          CACHE_CONTROL -> "no-cache, no-store, must-revalidate, max-age=0",
          PRAGMA -> "no-cache",
          EXPIRES -> "0"
        )
      )
    }

  }

}
