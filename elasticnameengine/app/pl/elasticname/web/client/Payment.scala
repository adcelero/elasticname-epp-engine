package pl.elasticname.web.client

import com.google.inject.Inject
import org.slf4j.{Logger, LoggerFactory}
import pl.elasticname.core.model._
import pl.elasticname.core.money.PayPal
import pl.elasticname.core.security.SecuredController
import pl.elasticname.core.service.ContactService
import pl.elasticname.protocol._
import pl.elasticname.protocol.helpers.Hash
import play.api.libs.json.Json
import play.api.libs.mailer.MailerClient
import play.api.mvc.{AbstractController, ControllerComponents}

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global

class Payment @Inject() (
                          paypal:PayPal,
                          contacts: ContactService,
                          mailer: MailerClient,
                          cc:ControllerComponents
                        ) extends SecuredController(cc) {

  val log:Logger = LoggerFactory.getLogger("core")

  def status = Action.async(parse.formUrlEncoded) { implicit request =>

    val order = paypal.orderById(request.body("orderId").headOption.getOrElse(""))

    if (order.status == "COMPLETED") {

      for {
        user <- Users.byName(request.session("userName"))
        contact <- contacts.availableContactFor(user.get, request.body("domainName").head, request.body("contactID").head)

        transaction <- Future.successful(
          paypal.asTransaction(
            order,
            user.get,
            contact.get,
            request.body("domainName").head,
            request.body("purchaseUrl").head
          )
        )

        transactionSaved <- PaymentTransactions.save(transaction)
        balanceToppedUp <- Payments.topUpBalance(user.get, transaction)

      } yield {

        if (transactionSaved && balanceToppedUp) {
          Payments.byTransactionId(transaction.id).foreach {
            case Some(payment) => Invoices.sendInvoiceEmail(user.get, payment, mailer)
            case None =>
              val txTime = transaction.dateCompleted.map(_.getTime).getOrElse(System.currentTimeMillis())
              val fallbackPayment = Payment(id = 0, date = new java.sql.Timestamp(txTime), amount = transaction.price)
              Invoices.sendInvoiceEmail(user.get, fallbackPayment, mailer)
          }
          Ok(Json.obj("success" -> true, "redirect" -> request.body("purchaseUrl").head))
        }
        else Ok(Json.obj("success" -> false, "msg" -> "Payment transaction wasn't properly saved"))
      }

    } else Future successful Ok(
      Json.obj("success" -> false, "msg" -> s"Transaction status is ${order.status}")
    )
  }

}
