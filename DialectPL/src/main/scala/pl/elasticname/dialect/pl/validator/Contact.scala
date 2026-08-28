package pl.elasticname.dialect.pl.validator

import pl.elasticname.protocol.Command

/**
  * Created by explorer on 24.05.2018.
  */
object Contact {

  def apply(cmd:Command):String = {
    if (cmd.contact.idRegistry.isEmpty) return "contact\\id cannot be empty"

    ""
  }

  def create(cmd:Command):String = {
    if (cmd.contact.name.isEmpty) return "contact\\name cannot be empty"
    if (cmd.contact.street.isEmpty || cmd.contact.street.get.isEmpty) return "contact\\street is required"
    if (cmd.contact.city.isEmpty || cmd.contact.city.get.isEmpty) return "contact\\city is required"
    if (cmd.contact.postalInfo.isEmpty) return "contact\\pc is required"
    if (cmd.contact.postalInfo.get.isEmpty) return "contact\\pc cannot be empty"
    if (cmd.contact.countryCode.isEmpty || cmd.contact.countryCode.get.isEmpty) return "contact\\cc is required"
    if (cmd.contact.email.isEmpty) return "contact\\email cannot be empty"

    ""
  }

  def delete(cmd:Command):String = {
    val baseRequirement = apply(cmd)
    if (baseRequirement != "") return baseRequirement

    ""
  }

  def info(cmd:Command):String = {
    val baseRequirement = apply(cmd)
    if (baseRequirement != "") return baseRequirement

    ""
  }
}
