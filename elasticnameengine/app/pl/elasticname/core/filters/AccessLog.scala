package pl.elasticname.core.filters

import akka.stream.Materializer
import com.google.inject.Inject
import play.api.Logger
import play.api.mvc.{Filter, RequestHeader, Result}

import scala.concurrent.{ExecutionContext, Future}

/**
  * Created by explorer on 23.04.2018.
  */
class AccessLog @Inject() (implicit val mat: Materializer, ec: ExecutionContext) extends Filter {

  override def apply(nextFilter: RequestHeader => Future[Result])(header: RequestHeader): Future[Result] = {

    val userAgent = header.headers.get("User-Agent").getOrElse("")
    val ip = header.connection.remoteAddress.getHostAddress
    val uri = header.uri
    val protocol = {
      if (header.connection.secure) "HTTPS"
      else "HTTP"
    }
    val requestStart = System.currentTimeMillis

    nextFilter(header) map { result =>

      val requestDuration = System.currentTimeMillis - requestStart
      val httpStatus = result.header.status

      Logger("accesslog").warn(s"$ip - took $requestDuration ms - $protocol $httpStatus $uri - $userAgent")

      result
    }
  }
}
