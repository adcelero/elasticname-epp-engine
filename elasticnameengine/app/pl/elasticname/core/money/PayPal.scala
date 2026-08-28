package pl.elasticname.core.money

import java.sql.{Date, Timestamp}
import java.time.{Instant, LocalDateTime}

import com.google.inject.Inject
import com.paypal.core.{PayPalEnvironment, PayPalHttpClient}
import com.paypal.orders.{Order, OrdersGetRequest}
import javax.inject.Singleton
import pl.elasticname.core.model.PaymentTransaction
import pl.elasticname.protocol.{Contact, User}
import play.api.Configuration
import play.api.libs.ws.WSClient

@Singleton
class PayPal @Inject() (config: Configuration)  {

  lazy val clientId:String = config.get[String]("payment.paypal.client_id")
  lazy val currency:String = config.get[String]("payment.paypal.currency")

  private val paypalClient = new PayPalHttpClient(
    new PayPalEnvironment.Live(
      clientId,
      config.get[String]("payment.paypal.secret")
    )
  )

  def orderById(orderId:String):Order = paypalClient.execute(new OrdersGetRequest(orderId)).result

  def asTransaction(order: Order, user:User, contact:Contact, domainName:String, purchaseUrl:String):PaymentTransaction = {

    val transactionDescription = purchaseUrl match {
      case "/domains/renew" => "przedłużenie domeny"
      case "/domains/register" => "rejestracja domeny"
      case _ => ""
    }

    PaymentTransaction(
      order.id(),
      order.status(),
      dateBegan = Date.valueOf(Timestamp.from(Instant.parse(order.createTime())).toLocalDateTime.toLocalDate),
      if (order.updateTime().nonEmpty) Some(Date.valueOf(Timestamp.from(Instant.parse(order.updateTime())).toLocalDateTime.toLocalDate))
      else None,
      user.id,
      contact.idRegistry,
      0,
      order.purchaseUnits().get(0).amountWithBreakdown.value.toDouble,
      order.purchaseUnits().get(0).amountWithBreakdown.currencyCode,
      transactionDescription,
      "PL",
      domainName,
      1,
      order.purchaseUnits().get(0).amountWithBreakdown.value.toDouble,
      purchaseUrl
    )
  }
}
