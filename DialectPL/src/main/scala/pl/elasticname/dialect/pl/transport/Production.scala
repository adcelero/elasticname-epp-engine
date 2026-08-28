package pl.elasticname.dialect.pl.transport

import java.util.concurrent.atomic.{AtomicBoolean, AtomicReference}
import akka.pattern._
import akka.actor.{ActorRef, ActorSystem}
import akka.util.Timeout
import com.google.inject.{Inject, Singleton}
import org.slf4j.{Logger, LoggerFactory}
import pl.elasticname.dialect.pl.Registry
import pl.elasticname.dialect.pl.action.{ReactTo, Read, Translate}
import pl.elasticname.dialect.pl.epp.{Greet, Login, Logout, Poll}
import pl.elasticname.protocol.{Command, Domain, RegistryParams}
import play.api.libs.json.{JsValue, Json}
import play.api.libs.ws.{WSClient, WSCookie}

import scala.concurrent.{ExecutionContext, Future, Promise}
import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.duration._
import scala.xml.Elem
import pl.elasticname.protocol.syntax.JsExpressions._

/**
  * Created by explorer on 04.11.2017.
  */
@Singleton
class Production @Inject()(
                            client: WSClient,
                            system: ActorSystem,
                            reactTo: ReactTo
                           ) {

  val log: Logger = LoggerFactory.getLogger("commandlog")

  private val sessionCookie = new AtomicReference[Option[WSCookie]](None)
  private val loginPromiseRef = new AtomicReference[Option[Promise[Option[WSCookie]]]](None)
  private val isReadingMessage = new AtomicBoolean(false)

  implicit val responseTimeOut: Timeout = 30.seconds
  private val httpTimeout = 15.seconds
  private val maxRetries = 2

  private lazy val reqistryConfigFactory = system.actorSelection(system / "registry.config").resolveOne()

  private var config: Option[RegistryParams] = None

  def apply(cmd: Command, registrar: ActorRef, retryCount: Int = 0): Future[JsValue] = {
    ensureSession(cmd).flatMap {
      case Some(session) =>
        val cfg = config.getOrElse(throw new IllegalStateException("Brak konfiguracji rejestru"))
        client.url(cfg.url)
          .withRequestTimeout(httpTimeout)
          .withHttpHeaders("Cookie" -> s"${session.name}=${session.value}")
          .post(Translate(cmd))
          .flatMap { rsp =>
            val epp = Translate(rsp.body)
            val cmdRsp = Read(rsp.body)

            if ((epp \\ "msgQ" \ "@count").nonEmpty && (epp \\ "msgQ" \@ "count").toInt > 0) {
              if (isReadingMessage.compareAndSet(false, true)) {
                receiveMsgFrom(epp, session, cfg).andThen { case _ => isReadingMessage.set(false) }
              }
            }

            if ((cmdRsp \ "relogin").isDefined) {
              sessionCookie.set(None)
              if (retryCount < maxRetries) {
                log.warn(s"Otrzymano błąd sesji 2002 dla komendy ${cmd.name}, ponawiam próbę (${retryCount + 1}/$maxRetries)...")
                apply(cmd, registrar, retryCount + 1)
              } else {
                log.error(s"Przekroczono limit ponowień logowania (max $maxRetries) dla komendy ${cmd.name}")
                Future.successful(Json.obj("success" -> false, "msg" -> "Registry.pl: Przekroczono limit ponowień sesji (błąd 2002)"))
              }
            } else {
              Future.successful(cmdRsp)
            }
          }
      case None =>
        Future.successful(Json.obj("success" -> false, "msg" -> "Error: could not obtain session to nask"))
    }.recover {
      case ex: Exception =>
        log.error(s"Błąd podczas wykonywania komendy ${cmd.name} w Production transport: ${ex.getMessage}", ex)
        Json.obj("success" -> false, "msg" -> s"Błąd komunikacji z rejestrem: ${ex.getMessage}")
    }
  }

  private def ensureSession(cmd: Command): Future[Option[WSCookie]] = {
    sessionCookie.get() match {
      case Some(cookie) => Future.successful(Some(cookie))
      case None =>
        loginPromiseRef.get() match {
          case Some(promise) =>
            log.debug("Logowanie w toku, oczekiwanie na zakończenie...")
            promise.future
          case None =>
            val newPromise = Promise[Option[WSCookie]]()
            if (loginPromiseRef.compareAndSet(None, Some(newPromise))) {
              log.debug("Brak sesji, rozpoczynam logowanie jako lider...")
              val loginFuture = performLogin(cmd)
              loginFuture.onComplete { result =>
                val cookieOpt = result.toOption.flatten
                sessionCookie.set(cookieOpt)
                loginPromiseRef.set(None)
                newPromise.tryComplete(result)
              }
              newPromise.future
            } else {
              ensureSession(cmd)
            }
        }
    }
  }

  private def receiveMsgFrom(epp: Elem, session: WSCookie, cfg: RegistryParams): Future[JsValue] = {
    val http = client.url(cfg.url).withRequestTimeout(httpTimeout)

    for {
      msgResult <- http.withHttpHeaders("Cookie" -> s"${session.name}=${session.value}").post(Poll.req()).map { rsp =>
        reactTo(Translate(rsp.body) \\ "response")
        Read(rsp.body)
      }
      ackResult <- http.withHttpHeaders("Cookie" -> s"${session.name}=${session.value}").post(Poll.ack(epp \\ "msgQ" \ "@id" mkString)).map { rsp =>
        Read(rsp.body)
      }
    } yield ackResult
  }

  private def getConfig(cmd: Command): Future[Option[RegistryParams]] = {
    if (config.isEmpty) {
      log.debug("pobieram konfiguracje polaczenia z rejestrem")

      for {
        configRepository <- reqistryConfigFactory
        registryConfig <- (configRepository ? cmd.domain.domainTld).map {
          case cfg: RegistryParams => Some(cfg)
          case _ => None
        }
      } yield {
        log.debug("ok - konfiguracja odebrana")
        config = registryConfig
        config
      }
    } else {
      Future.successful(config)
    }
  }

  private def performLogin(cmd: Command): Future[Option[WSCookie]] = {
    for {
      cfgOpt <- getConfig(cmd)
      cfg = cfgOpt.getOrElse(throw new IllegalStateException("Nie znaleziono konfiguracji dla TLD: " + cmd.domain.domainTld))

      _ <- client.url(cfg.url).withRequestTimeout(httpTimeout).post(Translate(Greet())).map { r =>
        log.info(" <- {}", r.body)
        Some(r)
      }.recover { case ex => log.warn("Greet warning: {}", ex.getMessage); None }

      _ <- client.url(cfg.url).withRequestTimeout(httpTimeout).post(Translate(Logout())).map { r =>
        log.info(" <- {}", r.body)
        Some(r)
      }.recover { case ex => log.warn("Logout warning: {}", ex.getMessage); None }

      cookie <- if (cfg.changePasswordAtLogin) {
        changePassword(cfg).map(_ => sessionCookie.get())
      } else {
        client.url(cfg.url).withRequestTimeout(httpTimeout).post(Translate(Login(cfg))).flatMap { rsp =>
          log.info(" <- {}", rsp.body)
          log.info(" HEADERS: " + rsp.headers)
          val login = Read(rsp.body)

          def extractCookie(r: play.api.libs.ws.WSResponse): Option[play.api.libs.ws.WSCookie] = {
            val cookies = r.headers.getOrElse("Set-Cookie", r.headers.getOrElse("set-cookie", Seq.empty))
            cookies.flatMap(c => "(?i)(JSESSIONID|SESSIONID)=([^;]+)".r.findFirstMatchIn(c).map(m => play.api.libs.ws.DefaultWSCookie(m.group(1), m.group(2)))).headOption
          }

          val extCookie = extractCookie(rsp)
          log.info(" EXTRACTED COOKIE: " + extCookie)

          if ((login \ "changePassword").isDefined) {
            changePassword(cfg).map(_ => sessionCookie.get().orElse(extCookie))
          } else {
            Future.successful(extCookie)
          }
        }
      }
    } yield {
      sessionCookie.set(cookie)
      cookie
    }
  }

  private def changePassword(cfg: RegistryParams): Future[JsValue] = {
    val newPassword = cfg.newPassword()

    for {
      login <- client.url(cfg.url).withRequestTimeout(httpTimeout).post(Translate(Login.passwd(cfg, password = newPassword))).map { rsp =>
        val cookies = rsp.headers.getOrElse("Set-Cookie", rsp.headers.getOrElse("set-cookie", Seq.empty))
        val extracted = cookies.flatMap(c => "(?i)(JSESSIONID|SESSIONID)=([^;]+)".r.findFirstMatchIn(c).map(m => play.api.libs.ws.DefaultWSCookie(m.group(1), m.group(2)))).headOption
        if (extracted.isDefined) sessionCookie.set(extracted)

        Read(rsp.body)
      }
      configRepository <- reqistryConfigFactory
    } yield {
      if (login is "success") {
        cfg.password = newPassword
        configRepository ! cfg
      }
      login
    }
  }

}
