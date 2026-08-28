package pl.elasticname.core.model

import java.sql.{Date, Timestamp}

import pl.elasticname.protocol.{Command, Contact, Domain, Host}
import slick.jdbc.GetResult
import slick.jdbc.MySQLProfile.api._

import scala.concurrent.duration._
import scala.concurrent.{Await, Future}
import scala.concurrent.ExecutionContext.Implicits.global

/**
  * Created by explorer on 19.02.2018.
  */
object Domains {

  private implicit val domainMapper = GetResult(domain => {
    new Domain(
      ns1 = domain.nextStringOption,
      ns2 = domain.nextStringOption,
      registrant = domain.nextString,
      contactAdmin = domain.nextStringOption,
      contactTech = domain.nextStringOption,
      name = domain.nextString,
      clientID = domain.nextStringOption,
      dateCreated = domain.nextTimestampOption(),
      dateExpire = domain.nextTimestampOption(),
      updateClientID = domain.nextStringOption,
      dateUpdated = domain.nextTimestampOption(),
      dateTransfered = domain.nextTimestampOption(),
      authinfo = domain.nextStringOption,
      book = domain.nextBooleanOption()
    )
  })

  /**
    * Gets the domain by its name and userID
    *
    * @param name
    * @param userID
    * @return
    */
  def byName(name: String, userID: Int):Future[Option[Domain]] = {

    DB.db.run(
      sql"""
         | SELECT ns1, ns2, registrant, contact_admin, contact_tech,
         | domains.name, domains.client_id, domains.date_created, date_expire,
         | domains.update_client_id, domains.date_updated,
         | domains.date_transfered, authinfo, book
         | from domains,contacts WHERE contacts.id_registry=domains.registrant
         | and domains.name=$name
         | and contacts.user_id=$userID
         """.stripMargin.as[Domain].headOption
    )
  }

  /**
    * Gets the domain by its name and the name of a user which this domain belong to
    *
    * @param name
    * @param userName
    * @return
    */
  def byName(name: String, userName: String):Future[Option[Domain]] = {

    DB.db.run(
      sql"""
           | SELECT ns1, ns2, registrant, contact_admin, contact_tech,
           | domains.name, domains.client_id, domains.date_created, date_expire,
           | domains.update_client_id, domains.date_updated,
           | domains.date_transfered, authinfo, book
           | from domains,contacts,users
           |
           | WHERE contacts.id_registry=domains.registrant and contacts.user_id=users.id
           | and domains.name=$name
           | and users.user=$userName
         """.stripMargin.as[Domain].headOption
    )
  }

  /**
    * Gets the domain only by its name - dangerous to use - can't be exposed for use to registrants
    *
    * @param name
    * @return
    */
  def byName(name: String):Future[Option[Domain]] = {

    DB.db.run(
      sql"""
         |SELECT ns1, ns2, registrant, contact_admin, contact_tech,
         | name, client_id, date_created, date_expire, update_client_id, date_updated,
         | date_transfered, authinfo, book
         | from domains WHERE name=$name
         """.stripMargin.as[Domain].headOption
    )
  }

  /**
    * Quantity of active domains by user
    *
    * @param userName
    * @return
    */
  def countActiveByUser(userName: String):Future[Int] = {
    DB.db.run(
      sql"""
           | select count(*) as quantity
           | from domains
           |
           | inner join contacts on
           | contacts.id_registry=domains.registrant
           |
           | inner join users on
           | contacts.user_id=users.id
           |
           | where users.user=$userName
           | and domains.date_expire>now()
           | and book=0
           |
           | order by domains.date_expire
      """.stripMargin.as[Int].head
    )
  }

  /**
    * Find user's domain by some expression in its name
    * 
    * @param userName
    * @return
    */
  def findByUser(userName: String, domain:String):Future[List[Domain]] = {
    DB.db.run(
      sql"""
           | select ns1, ns2, registrant, contact_admin, contact_tech,
           | domains.name, domains.client_id, domains.date_created, date_expire, domains.update_client_id,
           | domains.date_updated, domains.date_transfered, domains.authinfo, book
           | from domains
           |
           | inner join contacts on
           | contacts.id_registry=domains.registrant
           |
           | inner join users on
           | contacts.user_id=users.id
           |
           | where users.user=$userName
           | and domains.name like $domain
           | and book=0
           |
           | order by domains.date_expire
      """.stripMargin.as[Domain]
    ).map(domains => domains.toList)
  }

  def activeByUser(userName: String):Future[List[Domain]] = {
    DB.db.run(
      sql"""
           | select ns1, ns2, registrant, contact_admin, contact_tech,
           | domains.name, domains.client_id, domains.date_created, date_expire, domains.update_client_id,
           | domains.date_updated, domains.date_transfered, domains.authinfo, book
           | from domains
           |
           | inner join contacts on
           | contacts.id_registry=domains.registrant
           |
           | inner join users on
           | contacts.user_id=users.id
           |
           | where users.user=$userName
           | and domains.date_expire>now()
           | and book=0
           |
           | order by domains.date_expire
      """.stripMargin.as[Domain]
    ).map(domains => domains.toList)
  }

  /**
    * List of expiring domains by userName
    * @param userName
    * @return
    */
  def expiringByUser(userName: String):Future[List[Domain]] = {
    DB.db.run(
      sql"""
           | select ns1, ns2, registrant, contact_admin, contact_tech,
           | domains.name, domains.client_id, domains.date_created, date_expire, domains.update_client_id,
           | domains.date_updated, domains.date_transfered, domains.authinfo, book
           | from domains
           |
           | inner join contacts on
           | contacts.id_registry=domains.registrant
           |
           | inner join users on
           | contacts.user_id=users.id
           |
           | where users.user=$userName
           | and domains.date_expire between now() and date_add(now(), interval 1 month)
           | and book=0
           |
           | order by domains.date_expire
      """.stripMargin.as[Domain]
    ).map(domains => domains.toList)
  }

  def toReactivateByUser(userName: String):Future[List[Domain]] = {
    DB.db.run(
      sql"""
           | select ns1, ns2, registrant, contact_admin, contact_tech,
           | domains.name, domains.client_id, domains.date_created, date_expire, domains.update_client_id,
           | domains.date_updated, domains.date_transfered, domains.authinfo, book
           | from domains
           |
           | inner join contacts on
           | contacts.id_registry=domains.registrant
           |
           | inner join users on
           | contacts.user_id=users.id
           |
           | where users.user=$userName
           | and domains.date_expire<now() and date_add(domains.date_expire, interval 30 day)>now()
           | and book=0
           |
           | order by domains.date_expire
      """.stripMargin.as[Domain]
    ).map(domains => domains.toList)
  }

  def fillIn(cmd:Command):Future[Command] = {

    if (cmd.domain.name == null || cmd.domain.name.isEmpty) Future.successful(cmd)

    DB.db.run(
      sql"""
           |select ns1, ns2, registrant, contact_admin, contact_tech,
           | name, client_id, date_created, date_expire, update_client_id, date_updated,
           | date_transfered, authinfo, book
           | from domains where name=${cmd.domain.name}
         """.stripMargin.as[Domain].headOption
    ) map {
      case someDomain:Option[Domain] => new Command(
        name = cmd.name,
        login = cmd.login,
        domain = someDomain.get,
        raw = cmd.raw,
        user = cmd.user,
        paging = cmd.paging,
        contact = cmd.contact,
        host = cmd.host
      )
      case _ => cmd
    }
  }

  def save(domain: Domain):Future[Boolean] = {
    DB.db.run(
      sqlu"""
         insert into domains set
         name=${domain.name},
         authinfo=${domain.authinfo},
         book=${domain.book},
         client_id=${domain.clientID},
         update_client_id=${domain.updateClientID},
         ns1=${domain.ns1},
         ns2=${domain.ns2},
         registrant=${domain.registrant},
         contact_admin=${domain.contactAdmin},
         contact_tech=${domain.contactAdmin},
         date_created=${domain.dateCreated},
         date_updated=${domain.dateUpdated},
         date_expire=${domain.dateExpire},
         date_transfered=${domain.dateTransfered}
        """
    ) map (saved => saved > 0)

  }

  def updateDns(domainName:String, ns1:String, ns2:String):Future[Boolean] = {
    DB.db.run(
      sqlu"""
         update domains set ns1=$ns1, ns2=$ns2 where name=$domainName
        """
    ) map (nrSaved => nrSaved > 0)
  }

  def updateRegistrant(domainName:String, registrant:String):Future[Boolean] = {
    DB.db.run(
      sqlu"""
         update domains set registrant=$registrant where name=$domainName
        """
    ) map (nrSaved => nrSaved > 0)
  }

  def setStatus(domainName:String, status:String):Future[Boolean] = {
    DB.db.run(
      sqlu"""
         update domains set status=$status where name=$domainName
        """
    ) map (nrSaved => nrSaved > 0)
  }

  def setExpireDate(domainName:String, toDate:Timestamp):Future[Boolean] = {
    DB.db.run(
      sqlu"""
         update domains set date_expire=$toDate where name=$domainName
        """
    ) map (nrSaved => nrSaved > 0)
  }

  /**
    * Move the domain to the table with historical data regardless of it's status
    * @param domainName
    * @return
    */
  def retire(domainName: String):Future[Boolean] = {
    for {
      retireResult <- DB.db.run(
        sqlu"""
         insert into domains_history select * from domains where `name`=$domainName
          """
      ) map (moved => moved > 0)

      deleteResult <- DB.db.run(
        sqlu"""
         delete from domains where `name`=$domainName
          """
      ) map (moved => moved > 0)
    } yield retireResult && deleteResult
  }

}
