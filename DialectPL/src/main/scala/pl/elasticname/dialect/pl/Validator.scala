package pl.elasticname.dialect.pl

import akka.actor.Actor
import pl.elasticname.dialect.pl.validator.{Contact, Domain, Host, Registrar}
import pl.elasticname.protocol.Command

/**
  * Created by explorer on 22.10.2017.
  */
class Validator extends Actor  {

  private def analyze(cmd:Command):String = {
    cmd.name match {
      case "domainInfo" => Domain.info(cmd)
      case "domainCheck" => Domain.check(cmd)
      case "domainRegister" => Domain.create(cmd)
      case "domainRegisterNoCheck" => Domain.create(cmd)
      case "domainBook" => Domain.book(cmd)
      case "domainTransfer" => Domain.transfer(cmd)
      case "domainRenew" => Domain.renew(cmd)
      case "domainReactivate" => Domain.renew(cmd)

      case "autoRenewDisable" => Domain.renew(cmd)
      case "changeRegistrant" => Domain.changeRegistrant(cmd)
      case "domainDelegate" => Domain.delegate(cmd)

      case "contactCreate" => Contact.create(cmd)
      case "contactDelete" => Contact.delete(cmd)
      case "contactInfo" => Contact.info(cmd)

      case "hostDelete" => Host(cmd)
      case "hostInfo" => Host(cmd)
      case "hostCreate" => Host.create(cmd)
      case "hostUpdate" => Host.update(cmd)

      case "RegistrarBalance" => Registrar.balance(cmd)
      case "ListDomains" => Registrar.listDomains(cmd)

      case cmdName:String => s"Command $cmdName is not recognized"
    }
  }

  def receive = {
    case cmd:Command => sender ! analyze(cmd)
    case _ => sender ! "Validator could not validate the command"
  }
}
