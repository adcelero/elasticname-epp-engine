package pl.elasticname.core.service

import java.sql.Timestamp
import java.util.Date
import akka.pattern.ask
import akka.actor.ActorSystem
import akka.util.Timeout
import com.google.inject.Inject

import javax.inject.Singleton
import pl.elasticname.core.model.{Contacts, Users}
import pl.elasticname.core.{Executor, ValidatorFactory}
import pl.elasticname.protocol._
import pl.elasticname.protocol.helpers.Hash
import pl.elasticname.protocol.syntax.JsExpressions._
import play.api.libs.json.{JsValue, Json}

import java.time.{Instant, LocalDateTime}
import scala.concurrent.Future
import scala.concurrent.duration._
import scala.concurrent.ExecutionContext.Implicits.global

@Singleton
class ContactService @Inject()(execute: Executor, validate: ValidatorFactory, system: ActorSystem) {

  private implicit val timeout:Timeout = 5 seconds

  def run(cmd:Command):Future[JsValue] = {
    val roles = cmd.name match {
      case "contactCreate" => Array("root", "DomainCloudAPI", "web")
      case "contactDelete" => Array("root")
      case "contactInfo" => Array("root")
      case _ => Array.empty
    }

    if (roles.contains(cmd.user.accessType)) cmd.name match {
      case "contactCreate" => create(cmd)
      case "contactDelete" => delete(cmd)
      case "contactInfo" => info(cmd)

    } else Future.successful(Json.obj("success" -> false, "msg" -> "Access denied - user does not have access to this API"))

  }

  /**
    * Gets the contact for which we could create a domain
    *
    * @param user
    * @param contactID
    * @return
    */
  def availableContactFor(user:User, domainName:String, contactID:String):Future[Option[Contact]] = {
    for {
      contactByID <- if (contactID.nonEmpty) Contacts.byId(contactID, user.user) else Future.successful(None)

      contact <- if (contactByID.isDefined) Future.successful(contactByID.get)
      else Contacts.byUsername(user.user).map(contacts => contacts.head)

      availableContact <- if (contact.dateCreated.isDefined) Future.successful(Some(contact))
      else run(
        new Command(
          name = "contactCreate",
          Login(user.user, ""),
          new Domain(name = domainName),
          raw = Json.obj(),
          user,
          Paging(0,0),
          contact,
          new Host(name = "")
        )
      ).map(created => if (created is "success") Some(contact) else None )

    } yield availableContact
  }

  private def create(implicit cmd:Command):Future[JsValue] = {
    validate {

      case "" => for {
        user <- Users.byName(cmd.user.user)

        contact <- Contacts.byId(cmd.contact.idRegistry, cmd.user.user)

        createdResponse <- {
          if (cmd.contact.authinfo.isEmpty) {
            if (contact.isDefined && contact.get.authinfo.nonEmpty) cmd.contact.authinfo = contact.get.authinfo
            else cmd.contact.authinfo = Hash(16)
          }

          execute(cmd)
        }

        configFactory <- system.actorSelection(system / "registry.config").resolveOne()

        registryConfig <- configFactory ? cmd.domain.domainTld map {
          case config:RegistryParams => Some(config)
          case _ => None
        }

      } yield {

        if (createdResponse is "success") {

          if ((createdResponse \ "createDate").isDefined) {
            contact.get.dateCreated = Some( Date.from(Instant.parse((createdResponse \ "createDate").get.as[String])) )
          }

          implicit val config:RegistryParams = registryConfig.get
          Contacts.save(contact.get, user.get.id)
        }

        createdResponse
      }

      case error  => Future.successful(Json.obj(
        "success" -> false, "msg" -> error
      ))
    }
  }

  private def delete(implicit cmd:Command):Future[JsValue] = {
    validate {
      case "" =>

        for {
          contact <- Contacts.byId(cmd.contact.idRegistry)

          deleteResponse <- if (contact.isEmpty || contact.get.status.getOrElse("") == "ok") execute(cmd)
          else Future.successful(Json.obj(
            "success" -> false, "msg" -> s"Contact ${cmd.contact.idRegistry} can't be removed because of it's status"
          ))

          deleted <- if (deleteResponse is "success") Contacts.delete(cmd.contact.idRegistry)

          else Future.successful(false)
        } yield deleteResponse

      case error  => Future.successful(Json.obj(
        "success" -> false, "msg" -> error
      ))
    }
  }

  private def info(implicit cmd:Command):Future[JsValue] = {
    validate {
      case "" => execute(cmd)
      case error  => Future.successful(Json.obj(
        "success" -> false, "msg" -> error
      ))
    }
  }

}
