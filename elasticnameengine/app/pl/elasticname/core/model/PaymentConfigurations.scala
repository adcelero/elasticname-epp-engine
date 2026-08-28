package pl.elasticname.core.model

import slick.jdbc.GetResult
import slick.jdbc.MySQLProfile.api._

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global

object PaymentConfigurations {

  implicit val configMapper = GetResult(config => PaymentConfiguration(
    merchantID = config.nextInt.toString,
    shopID = config.nextInt.toString,
    shippingCost = config.nextDouble,
    apiVersion = config.nextString,
    channel = config.nextInt,
    encoding = config.nextString,
    crc = config.nextString
  ))

  def byProvider(name:String):Future[Option[PaymentConfiguration]] = {
    DB.db.run(
      sql"""
         select merchant_id, shop_id, shipping_cost, api_version, channel, encoding, crc
         from payment_configuration where provider=$name
        """.as[PaymentConfiguration].headOption
    )
  }
}

case class PaymentConfiguration(merchantID: String, shopID:String, shippingCost: Double,
                                apiVersion:String, channel:Int, encoding:String, crc:String)