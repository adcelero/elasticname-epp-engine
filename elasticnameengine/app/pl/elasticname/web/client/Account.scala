package pl.elasticname.web.client

import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.model._
import pl.elasticname.core.security.SecuredController
import play.api.mvc.ControllerComponents
import scala.concurrent.ExecutionContext.Implicits.global

/**
  * Created by explorer on 20.05.2018.
  */
@Singleton
class Account @Inject()(cc:ControllerComponents) extends SecuredController(cc) {

  def dashboard = whenLoggedIn { implicit request =>

    for {
      domainsExpiring <- Domains.expiringByUser(request.session("userName"))
      domainsToReactivate <- Domains.toReactivateByUser(request.session("userName"))
      domainsActive <- Domains.countActiveByUser(request.session("userName"))
    } yield Ok(views.html.client.account.dashboard(
      domainsActive,
      domainsExpiring,
      domainsToReactivate
    ))
  }

  def payments(pageNr:Int) = whenLoggedIn { implicit request =>

    for {
      payments <- Payments.byUsername(request.session("userName"))
      user <- Users.byName(request.session("userName"))
    } yield Ok(views.html.client.account.payments(
      payments,
      pageNr,
      user.get
    ))
  }

  def invoices(pageNr:Int) = whenLoggedIn { implicit request =>

    for {
      payments <- Payments.byUsername(request.session("userName")).map(_.filter(_.amount > 0))
      user <- Users.byName(request.session("userName"))
    } yield Ok(views.html.client.account.invoices(
      payments,
      pageNr,
      user.get
    ))
  }

  def transactions(pageNr:Int) = whenLoggedIn { implicit request =>

    for {
      transactions <- Transactions.byUsername(request.session("userName"))
      user <- Users.byName(request.session("userName"))
    } yield Ok(views.html.client.account.transactions(
      transactions,
      pageNr,
      user.get
    ))
  }
}
