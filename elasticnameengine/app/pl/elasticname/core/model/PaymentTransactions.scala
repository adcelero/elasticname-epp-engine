package pl.elasticname.core.model

import java.sql.Date

import slick.jdbc.GetResult
import slick.jdbc.MySQLProfile.api._

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global

object PaymentTransactions {

  private implicit val mapper = GetResult ( paymentTransaction => PaymentTransaction(
      id = paymentTransaction.nextString,
      dateBegan = paymentTransaction.nextDate,
      dateCompleted = paymentTransaction.nextDateOption,
      status = paymentTransaction.nextString,
      userId = paymentTransaction.nextInt,
      contactID = paymentTransaction.nextString,
      priceId = paymentTransaction.nextInt,
      price = paymentTransaction.nextDouble,
      currency = paymentTransaction.nextString,
      description = paymentTransaction.nextString,
      language = paymentTransaction.nextString,
      productName = paymentTransaction.nextString,
      quantity = paymentTransaction.nextInt,
      singlePrice = paymentTransaction.nextDouble,
      purchaseUrl = paymentTransaction.nextString,
      providerTransactionID = paymentTransaction.nextIntOption,
      paymentMethodID = paymentTransaction.nextIntOption,
      transactionTitle = paymentTransaction.nextStringOption
    )
  )

  def byId(id:String):Future[Option[PaymentTransaction]] = {

    DB.db.run(
      sql"""
            select
            id, date_began, date_completed, `status`, user_id, contact_id,price_id,price_amount,currency,description,language,
            product_name,product_quantity,product_price, purchase_url, provider_transaction_id,
            provider_payment_method_id,provider_transaction_title
           from payment_transaction where id=$id
        """.as[PaymentTransaction].headOption
    )
  }

  def save(transaction:PaymentTransaction):Future[Boolean] = {

    DB.db.run(
      sqlu"""
      insert into payment_transaction set
        `status`=${transaction.status},
        date_began=${transaction.dateBegan},
        id=${transaction.id},
        user_id=${transaction.userId},
        contact_id=${transaction.contactID},
        price_id=${transaction.priceId},
        price_amount=${transaction.price},
        currency='PLN',
        description=${transaction.description},
        language=${transaction.language},
        product_name=${transaction.productName},
        product_quantity=${transaction.quantity},
        product_price=${transaction.singlePrice},
        purchase_url=${transaction.purchaseUrl}
        """
    ).map(_ > 0)
  }

  def statusUpdate(transactionID:String, providerTransactionID:Int, paymentMethodID:Int, transactionTitle:String):Future[Boolean] = {

    DB.db.run(
      sqlu"""
         update payment_transaction set
         `status`='completed',
         date_completed=now(),
         provider_transaction_id=$providerTransactionID,
         provider_payment_method_id=$paymentMethodID,
         provider_transaction_title=$transactionTitle
         where id=$transactionID
        """
    ).map(_ > 0)
  }
}

case class PaymentTransaction(
                               id:String,
                               status:String = "", dateBegan:Date, dateCompleted:Option[Date],
                               userId:Int, contactID:String, priceId:Int,
                               price:Double, currency:String, description: String,
                               language: String,  productName:String, quantity:Int, singlePrice:Double,
                               purchaseUrl:String, providerTransactionID:Option[Int] = None,
                               paymentMethodID:Option[Int] = None,
                               transactionTitle:Option[String] = None,

                             ) {



}
