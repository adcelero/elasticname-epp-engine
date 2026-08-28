package pl.elasticname.web.pub

import akka.pattern.{AskTimeoutException, ask}
import akka.actor.ActorSystem
import akka.util.Timeout
import com.google.inject.{Inject, Singleton}
import pl.elasticname.core.model.{Contacts, Suggestions, Users}
import pl.elasticname.protocol.{Contact, RegistryParams}
import pl.elasticname.protocol.syntax.NameExtensions._
import play.api.libs.mailer.{Email, MailerClient}
import play.api.mvc.{MessagesAbstractController, MessagesControllerComponents}

import scala.concurrent.duration._
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

/**
  * Created by explorer on 25.04.2018.
  */
@Singleton
class Account @Inject()(
                         mail: MailerClient,
                         cc: MessagesControllerComponents,
                         system: ActorSystem
                       ) extends MessagesAbstractController(cc) {

  implicit val timeout:Timeout = 5 seconds

  def createLogin = Action.async(parse.tolerantFormUrlEncoded) { implicit request =>

    Future.successful(
      Ok(views.html.pub.account.createlogin()(request.session, request.messages))
    )
  }

  def logout = Action.async {
    Future.successful(Redirect("/").withNewSession)
  }

  def login = Action.async(parse.tolerantFormUrlEncoded) { implicit request =>

    if (request.body.contains("login") && request.body.contains("password")) {

      Users.byNamePwd(
        request.body("login").head,
        request.body("password").head
      ) map {

        case someUser if someUser.isDefined =>

          Redirect(
            if (request.session.get("domain_name").isDefined) "/basket/register-domain"
            else "/account/dashboard"
          ).withSession(request.session + ("userName" -> someUser.get.user))
            .addingToSession("priceList" -> someUser.get.priceList.toString)
            .addingToSession("accessType" -> someUser.get.accessType)


        case _ =>
          Ok(views.html.pub.account.login(Some(request.messages("www.public.login_incorrect_user_password")))(request.session, request.messages))
            .withSession(request.session + ("unloggedUser" -> request.body("login").head))

      }

    } else Future.successful(
      Ok(views.html.pub.account.login(None)(request.session, request.messages))
    )

  }

  def resetPassword = Action.async(parse.tolerantFormUrlEncoded) { implicit request =>

    val bodyEmail = request.body.get("email").flatMap(_.headOption).map(_.trim).filter(_.nonEmpty)
    val sessionEmail = request.session.get("resetEmail").orElse(request.session.get("unloggedUser"))
    val currentEmail = bodyEmail.orElse(sessionEmail)

    val resetCode = request.body.get("resetcode").flatMap(_.headOption).map(_.trim).filter(_.nonEmpty)
    val newPassword = request.body.get("newpassword").flatMap(_.headOption).filter(_.nonEmpty)

    if (resetCode.isDefined && newPassword.isDefined && currentEmail.isDefined) {
      val email = currentEmail.get
      for {
        user <- Users.byNameNonce(email, resetCode.get)
        passwordSaved <- if (user.isDefined) Users.change(newPassword.get, forEmail = email) else Future.successful(false)
      } yield {
        if (passwordSaved && user.isDefined) {
          Redirect("/account/dashboard")
            .withSession(request.session + ("userName" -> user.get.user))
            .removingFromSession("resetEmail", "unloggedUser")
            .addingToSession("priceList" -> user.get.priceList.toString)
            .addingToSession("accessType" -> user.get.accessType)
        } else {
          Ok(views.html.pub.account.resetpassword_step2(
            Some(request.messages("www.public.reset_incorrect_code")),
            Some(email)
          )(request.session, request.messages))
        }
      }
    } else if (bodyEmail.isDefined) {
      val email = bodyEmail.get
      for {
        user <- Users.byName(email)
        newCode <- if (user.isDefined) Users.getNonce(email, Some(6)) else Future.successful("")
      } yield {
        if (user.isDefined && newCode.nonEmpty) {
          mail.send(
            Email(
              subject = request.messages("www.public.reset_mail_title"),
              from = "info@adcelero.pl",
              to = Seq(user.get.user),
              bodyHtml = Some(views.html.pub.mail.resetpassword(newCode).toString())
            )
          )
        }
        Ok(views.html.pub.account.resetpassword_step2(None, Some(email))(request.session, request.messages))
          .withSession(request.session + ("resetEmail" -> email))
      }
    } else {
      Future.successful(Ok(views.html.pub.account.resetpassword(None)(request.session, request.messages)))
    }
  }

  def create = Action.async(parse.tolerantFormUrlEncoded) { implicit request =>

    if (request.body.contains("email") && request.body.contains("password")) {

      val tld = request.session.get("domain_name").get.tld

      for {
        userID <- Users.create(request.body("email").head, request.body("password").head)

        configFactory <- system.actorSelection(system / "registry.config").resolveOne()

        registryConfig <- (configFactory ? tld).map {

          case config:RegistryParams => Some(config)

          case _ => None

        }.recover {
          case ex:AskTimeoutException => None
        }

        contactID <- if (registryConfig.isDefined) {
          implicit val config: RegistryParams = registryConfig.get
          Contacts.nextID().map(contactID => Some(contactID))

        } else Future.successful(None)

        contactCreated <- {
          implicit val config: RegistryParams = registryConfig.get

          val contact = new Contact(
            idRegistry = contactID.getOrElse(""),
            name = request.body("name").head,
            organization = request.body("company").headOption,
            street = request.body("street").headOption,
            postalInfo = request.body("post_code").headOption,
            city = request.body("city").headOption,
            countryCode = Some("PL"),
            phone = request.body("telefon").headOption,
            email = request.body("email").headOption,
            clientID = "software"
          )

          Contacts.save(contact, userID)
        }

        user <- Users.byName(request.body("email").head)

      } yield Redirect("/basket/register-domain").withSession(
        request.session + ("userName" -> request.body("email").head)

      ).addingToSession("priceList" -> user.get.priceList.toString)
        .addingToSession("accessType" -> user.get.accessType)

    } else Future.successful(
      Ok(views.html.pub.account.create()(request.session, request.messages))
    )
  }
}
