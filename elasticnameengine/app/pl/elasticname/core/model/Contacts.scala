package pl.elasticname.core.model

import akka.actor.ActorSystem
import pl.elasticname.protocol.helpers.Hash
import pl.elasticname.protocol.{Contact, Domain, RegistryParams}
import slick.jdbc.GetResult
import slick.jdbc.MySQLProfile.api._

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

/**
  * Created by explorer on 25.02.2018.
  */
object Contacts {

  private implicit val contactMapper = GetResult(contact => {

    new Contact(
      idRegistry = contact.nextString,
      status = contact.nextStringOption,
      postalInfo = contact.nextStringOption,
      name = contact.nextString,
      organization = contact.nextStringOption,
      street = contact.nextStringOption,
      city = contact.nextStringOption,
      countryCode = contact.nextStringOption,
      phone = contact.nextStringOption,
      fax = contact.nextStringOption,
      email = contact.nextStringOption,
      clientID = contact.nextString,
      dateCreated = contact.nextDateOption,
      updateClientID = contact.nextStringOption,
      dateUpdated = contact.nextDateOption,
      dateTransfered = contact.nextDateOption,
      authinfo = contact.nextString
    )
  })

  def byUsername(userName: String):Future[List[Contact]] = {
    DB.db.run(
      sql"""
           | select id_registry,status,postal_info,name,organization,street,city,country_code,telephone,
           | fax,email,client_id,date_created,update_client_id,date_updated, date_transfered,auth_info
           | from users
           |
           | inner join contacts on
           | contacts.user_id=users.id
           |
           | where users.user=$userName
         """.stripMargin.as[Contact]
    ).map(contacts => contacts.toList)
  }

  /**
    * Contact data by its ID
    *
    * @param idRegistry
    * @return
    */
  def byId(idRegistry: String):Future[Option[Contact]] = {
    DB.db.run(
      sql"""
           | select id_registry,status,postal_info,name,organization,street,city,country_code,telephone,
           | fax,email,client_id,date_created,update_client_id,date_updated, date_transfered,auth_info
           | from contacts
           | where id_registry=$idRegistry
         """.stripMargin.as[Contact].headOption
    )
  }

  def byId(idRegistry: String, userName:String):Future[Option[Contact]] = {
    DB.db.run(
      sql"""
           | select id_registry,status,postal_info,name,organization,street,city,country_code,telephone,
           | fax,email,client_id,date_created,update_client_id,date_updated, date_transfered,auth_info
           | from contacts
           |
           | inner join users on
           | users.id=contacts.user_id
           |
           | where id_registry=$idRegistry and users.user=$userName
         """.stripMargin.as[Contact].headOption
    )
  }

  def nextID()(implicit config:RegistryParams):Future[String] = {
    val contactPrefixLike = config.contactPrefix + "%"

    DB.db.run(
      sql"""
           select id_registry from contacts where id_registry like $contactPrefixLike order by id_registry desc limit 1
        """.as[String].headOption
    ).map { currentID =>
      if (currentID.isDefined) {
        val nr = "000" + (currentID.get.replace(config.contactPrefix, "").toInt + 1)
        config.contactPrefix + nr.substring(nr.length - 4, nr.length)
      }
      else config.contactPrefix + "0001"
    }
  }

  /**
    *
    *
    * @param contact
    * @param userID
    * @return
    */
  def save(contact: Contact, userID: Int)(implicit config:RegistryParams):Future[Boolean] = {

    for {
      contactID <- if (contact.idRegistry.isEmpty) nextID().map(contactID => Some(contactID)) else Future.successful(None)

      contactCreated <- {
        if (contactID.isDefined) contact.idRegistry = contactID.get
        if (contact.authinfo.isEmpty) contact.authinfo = Hash(16)

        val sqlDates = (if (contact.dateCreated.isDefined) s",date_created='${contact.dateCreated.get.formatted("%tF %1$tT")}'" else "") +
          (if (contact.dateUpdated.isDefined) s",date_updated='${contact.dateCreated.get.formatted("%tF %1$tT")}'" else "")


        DB.db.run(
          sqlu"""insert into contacts set
              user_id=$userID,
              id_registry=${contact.idRegistry},
              organization=${contact.organization.getOrElse("")},
              name=${contact.name},
              street=${contact.street.getOrElse("")},
              postal_info=${contact.postalInfo.getOrElse("")},
              city=${contact.city.getOrElse("")},
              country_code=${contact.countryCode.getOrElse("")},
              telephone=${contact.phone.getOrElse("")},
              fax=${contact.fax.getOrElse("")},
              email=${contact.email.getOrElse("")},
              client_id=${contact.clientID},
              auth_info=${contact.authinfo}
              #$sqlDates

             on duplicate key update
             organization=${contact.organization.getOrElse("")},
             name=${contact.name},
             street=${contact.street.getOrElse("")},
             postal_info=${contact.postalInfo.getOrElse("")},
             city=${contact.city.getOrElse("")},
             country_code=${contact.countryCode.getOrElse("")},
             telephone=${contact.phone.getOrElse("")},
             fax=${contact.fax.getOrElse("")},
             email=${contact.email.getOrElse("")}
             #$sqlDates
         """
        )
      }
    } yield contactCreated > 0
  }

  def delete(idRegistry: String):Future[Boolean] = {
    DB.db.run(
      sqlu"""
           delete from contacts where id_registry=$idRegistry
         """
    ) map (deleted => deleted > 0)
  }
}
