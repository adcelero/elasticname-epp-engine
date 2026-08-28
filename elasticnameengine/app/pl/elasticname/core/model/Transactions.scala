package pl.elasticname.core.model

import java.sql.Timestamp

import slick.jdbc.GetResult
import slick.jdbc.MySQLProfile.api._

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global

object Transactions {

  private implicit val transactionMapper = GetResult(transaction => Transaction(
    domain = transaction.nextString,
    actionType = transaction.nextString,
    time = transaction.nextTimestamp,
    priceNet = transaction.nextFloat.doubleValue,
    priceGross = transaction.nextFloat.doubleValue
  ))

  def byUsername(userName:String):Future[List[Transaction]] = {
    DB.db.run(
      sql"""
           select domain, action_type, transation_time, price_net, price_gross from transactions

           inner join users on
           users.id=transactions.user_id

           where users.user=$userName

           order by transation_time desc
      """.as[Transaction]
    ).map(transactions => transactions.toList)
  }
}

case class Transaction(domain:String, actionType:String, time:Timestamp, priceNet:Double, priceGross:Double)
