package pl.elasticname.core


import slick.jdbc.MySQLProfile.api._
import akka.actor.Props
import com.google.inject.AbstractModule
import pl.elasticname.core.dns.DNS
import pl.elasticname.core.model.RegistryConfig
import pl.elasticname.core.poll.PollProcessing
import play.libs.akka.AkkaGuiceSupport

/**
  * Created by explorer on 21.12.16.
  */
class Module extends AbstractModule with AkkaGuiceSupport {

  override def configure():Unit = {
    bindActor[RegistryConfigFactory](classOf[RegistryConfigFactory], "registry.config")
    bindActor[PollProcessing](classOf[PollProcessing], "PollProcessing")

    bindActor[DNS](classOf[DNS], "dns")
  }

}
