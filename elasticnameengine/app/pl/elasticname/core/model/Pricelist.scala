package pl.elasticname.core.model

import com.google.inject.{Inject, Singleton}
import pl.elasticname.protocol.{Command, User}
import play.api.libs.json.JsValue
import slick.jdbc.GetResult
import slick.jdbc.MySQLProfile.api._

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global

/**
  * Created by explorer on 25.10.2017.
  */
object Pricelist {


  implicit val priceParser = GetResult(price => Price(
    id = price.nextInt,
    domain = price.nextString,
    nett = price.nextFloat,
    gross = price.nextFloat,
    cmdName = price.nextString
  ))

  def forTransaction(cmd:Command, user:User):Future[Option[Price]] = {

    val priceList = user.priceList

    DB.db.run(
      sql"""
         select pricelist_map.id, domain, price_net, price_gross, operation_type
         from pricelist_map

         inner join pricelist on
         pricelist.id=pricelist_map.pricelist_id

         where pricelist.id=$priceList and pricelist_map.operation_type=${cmd.name} and domain=${cmd.domain.domainKind}
        """.as[Price].headOption
    )
  }

  def forDomain(name:String, cmdType: String, priceList:Int):Future[Option[Price]] = {

    val domain = name.substring(name.indexOf("."))

    DB.db.run(
      sql"""
            select id, domain, price_net, price_gross, operation_type
            from pricelist_map
            where domain=$domain and operation_type=$cmdType and pricelist_id=$priceList
      """.as[Price].headOption
    )
  }

  def pricesPerTypes(priceList:Int):Future[List[Price]] = {

    DB.db.run(
      sql"""
         select id, domain, price_net, price_gross, operation_type
         from pricelist_map
         where pricelist_id=$priceList
         and operation_type in ('domainRegister', 'domainRenew')
         order by domain, operation_type
        """.as[Price]
    ).map(_.toList)
  }
}

case class Price(id:Int, domain:String, nett:Float, gross:Float, cmdName:String)
