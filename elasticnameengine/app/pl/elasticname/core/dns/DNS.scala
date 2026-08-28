package pl.elasticname.core.dns

import java.nio.file.{Files, Paths}

import akka.actor.Actor
import com.google.inject.{Inject, Singleton}
import play.api.Configuration
import play.api.libs.json.Json

import scala.collection.JavaConverters._

@Singleton
class DNS @Inject() (config: Configuration) extends Actor {

  val bindPath: String = config.getOptional[String]("dns.bind.path").getOrElse("/etc/bind")
  val namedConfLocal: String = config.getOptional[String]("dns.bind.named_conf_local").getOrElse(s"$bindPath/named.conf.local")

  def zoneOf(domain:String):Option[ZoneDefinition] = {
    val cleanDomain = domain.stripSuffix(".")
    val zoneFile = Paths.get(s"$bindPath/$cleanDomain.db")

    if (!zoneFile.toFile.isFile) None
    else Some(
      Zone(
        forDomain = cleanDomain,
        Files.readAllLines(zoneFile).asScala.map ( zoneLine => Records.asRecord(zoneLine) )
          .filter(record => record.nonEmpty).map(record => record.get).toList
      )
    )
  }

  override def receive = {

    case newZone:ZoneDefinition if newZone.records.nonEmpty =>
      val cleanDomain = newZone.domain.stripSuffix(".")

      val finalZone = zoneOf(cleanDomain) match {
        case zoneBefore:Option[ZoneDefinition] if zoneBefore.nonEmpty => Zone(
          forDomain = cleanDomain,
           newZone.records ++ zoneBefore.get.records
        )
        case _ => Zone(cleanDomain, newZone.records)
      }

      val zoneFilePath = s"$bindPath/$cleanDomain.db"
      Zone.saveTo(Paths.get(zoneFilePath), finalZone)
      Zone.ensureNamedConfEntry(cleanDomain, zoneFilePath, namedConfLocal)
      Zone.reloadBind(cleanDomain)

      sender ! finalZone

    case zone:ZoneDefinition if zone.records.isEmpty =>
      sender ! Json.obj("success" -> false, "msg" -> "Przesłana definicja strefy jest pusta")

    case _ =>
      sender ! Json.obj("success" -> false, "msg" -> "Komunikat nie został zrozumiany")
  }
}
