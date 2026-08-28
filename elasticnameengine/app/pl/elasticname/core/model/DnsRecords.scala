package pl.elasticname.core.model

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global
import slick.jdbc.MySQLProfile.api._
import pl.elasticname.core.dns.{Record, Zone, ZoneDefinition}
import slick.jdbc.GetResult

object DnsRecords {

  private implicit val zoneMapper = GetResult(record => new Record(
    domain = record.nextString,
    ttl = record.nextInt,
    recordClass = record.nextString,
    recordType = record.nextString,
    content = record.nextString
  ))

  def read(forDomain:String):Future[ZoneDefinition] = {
    DB.db.run(
      sql"""
         select
         domain, ttl, class, type, content
         from dns_records where domainname=$forDomain
         """.as[Record]
    ).map(records => Zone(forDomain, records.toList) )
  }

  def update(zone:ZoneDefinition):Future[Boolean] = {
    DB.db.run(
      DBIO.sequence(

        List(
          sqlu"delete from dns_records where domainname=${zone.domain}"
        ) ++ zone.records.map { record =>

          sqlu"""
            insert ignore into dns_records set
            domainname=${zone.domain},
            domain=${record.domain},
            ttl=${record.ttl},
            class=${record.recordClass},
            type=${record.recordType},
            content=${record.content}
         """
        }.toList
      )
    ).map(saved => saved.sum > 0)
  }

  def save(zone:ZoneDefinition):Future[Boolean] = {
    DB.db.run(
      DBIO.sequence(
        zone.records.map { record =>
          sqlu"""
             insert ignore into dns_records set
             domainname=${zone.domain},
             domain=${record.domain},
             ttl=${record.ttl},
             class=${record.recordClass},
             type=${record.recordType},
             content=${record.content}
            """
        }
      )
    ).map(listResults => listResults.sum > 0)
  }

}
