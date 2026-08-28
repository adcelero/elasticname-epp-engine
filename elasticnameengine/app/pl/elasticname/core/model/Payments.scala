package pl.elasticname.core.model

import java.sql.Timestamp

import pl.elasticname.protocol.User
import slick.jdbc.GetResult
import slick.jdbc.MySQLProfile.api._

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global

object Payments {

  private implicit val paymentMapper = GetResult(payment => Payment(
    id = payment.nextInt(),
    date = payment.nextTimestamp(),
    amount = payment.nextFloat().doubleValue()
  ))

  def byUsername(userName:String):Future[List[Payment]] = {

    DB.db.run(
      sql"""
         select payments.id, payment_date, amount from payments

         inner join users on
         users.id=payments.user_id

         where users.user=$userName

         order by payment_date desc
        """.as[Payment]
    ).map(payments => payments.toList)
  }

  def topUpBalance(user:User, transaction: PaymentTransaction):Future[Boolean] = {

    for {
      user <- Users.byId(user.id)

      paymentAdded <- DB.db.run(
          sqlu"""
               insert into payments set
               user_id=${user.get.id},
               payment_date=${transaction.dateCompleted.get},
               amount=${transaction.price},
               balance_afterpayment=${user.get.balance + transaction.price / 1.23},
               payment_transaction_id=${transaction.id}
          """
        ).map(_ > 0)

      balanceToppedUp <- DB.db.run(
        sqlu"""
           update users set
           balance=${user.get.balance + transaction.price / 1.23}
           where id=${user.get.id}
          """
      ).map(_ > 0)

    } yield paymentAdded & balanceToppedUp
  }

  def byTransactionId(transactionId: String): Future[Option[Payment]] = {
    DB.db.run(
      sql"""
         select payments.id, payment_date, amount from payments
         where payment_transaction_id=$transactionId
         order by id desc limit 1
      """.as[Payment].headOption
    )
  }
}

case class Payment(id:Int = 0, date:Timestamp, amount:Double)
