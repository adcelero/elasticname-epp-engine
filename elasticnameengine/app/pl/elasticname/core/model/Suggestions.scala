package pl.elasticname.core.model

import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.service.DomainService
import pl.elasticname.protocol._
import pl.elasticname.protocol.syntax.NameExtensions._
import pl.elasticname.protocol.syntax.JsExpressions._
import play.api.libs.json.Json
import slick.jdbc.GetResult
import slick.jdbc.MySQLProfile.api._

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

/**
  * Created by explorer on 03.05.2018.
  */
@Singleton
class Suggestions @Inject()(domains: DomainService) {

  def domainsForKeywords(keywords:String, priceList:Int):Future[List[Price]] = {
    val subdomain = {
      if (keywords.contains(".")) keywords.headLevel
      else keywords
    } replaceAll("\\s+","")

    val chosenTld = if (keywords.contains(".")) keywords.tailLevel else ""


    implicit val priceParser = GetResult(price => Price(
      id = price.nextInt,
      domain = price.nextString,
      nett = price.nextFloat,
      gross = price.nextFloat,
      cmdName = price.nextString
    ))

    val availableDomains = for {

      checkedDomains <- DB.db.run(
        sql"""
        select id, domain, price_net, price_gross, operation_type
        from pricelist_map
        where pricelist_id=$priceList and operation_type='domainRegister' and domain<>$chosenTld

           order by domain
        """.as[Price]
      ) flatMap { prices =>

        val allDomains = prices.map ( price =>  Price(
          price.id,
          s"$subdomain${price.domain}",
          price.nett,
          price.gross,
          price.cmdName
        )).map(price => canRegister(price.domain).map {

          case true => Some(price)
          case false =>
            None
        })

        Future.foldLeft(allDomains)(List[Price]())( (checkedDomains,domain) =>
          if (domain.isDefined) domain.get :: checkedDomains else checkedDomains
        )
      }

      chosenDomain <- if (keywords.contains(".")) {
        Pricelist.forDomain(keywords, "domainRegister", priceList).flatMap ( price =>

          if (price.isDefined) canRegister(keywords).map {

            case true => Some(Price(
              price.get.id,
              s"$subdomain$chosenTld",
              price.get.nett,
              price.get.gross,
              price.get.cmdName
            ))
            case false => None

          } else Future.successful(None)
        )

      } else Future.successful(None)

    } yield {

      if (chosenDomain.isDefined) chosenDomain.get :: checkedDomains
      else checkedDomains
    }

    availableDomains
  }

  private def canRegister(domain:String):Future[Boolean] = {

    for {
      system <- Users.byName("system")
      checkResult <- domains.run(new Command(
        name = "domainCheck",
        login = Login(userName = "system", password = ""),
        domain = new Domain(
          name = domain
        ),
        raw = Json.obj(),
        user = system.get,
        Paging(0, 0),
        contact = new Contact(""),
        host = new Host(name = "")
      ))
    } yield if ((checkResult \ "available").isDefined) checkResult is "available" else false

  }

}
