package pl.elasticname.dialect.pl.validator

import pl.elasticname.protocol.Command

/**
  * Created by explorer on 19.02.2018.
  */
object Registrar {

  def balance(cmd: Command):String = {
    if (cmd.domain == null || cmd.domain.domainTld == null || cmd.domain.domainTld.isEmpty) {
      return "Registry not found - at least tld in domain\nname must be set to recognize the right registry"
    }

    ""
  }

  def listDomains(cmd: Command):String = {
    if (cmd.paging.limit <= 0) return "paging\\limit should be greater than 0"

    ""
  }

}
