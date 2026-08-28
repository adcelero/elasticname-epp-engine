package pl.elasticname.dialect.pl

import com.google.inject.AbstractModule
import play.libs.akka.AkkaGuiceSupport

/**
  * Created by explorer on 22.10.2017.
  */
class Module extends AbstractModule with AkkaGuiceSupport {

  def configure() = {
    bindActor[Validator](classOf[Validator], "validator.pl")
    bindActor[Registry](classOf[Registry], "registry.pl")
  }
}
