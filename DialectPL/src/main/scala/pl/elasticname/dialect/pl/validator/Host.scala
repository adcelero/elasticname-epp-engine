package pl.elasticname.dialect.pl.validator

import pl.elasticname.protocol.Command

object Host {

  def apply(cmd:Command):String = {
    if (cmd.host.name == null || cmd.host.name.isEmpty) "host\\name is required"
    else ""
  }

  def info(cmd:Command):String = apply(cmd)

  def create(cmd:Command):String = {
    val baseRequirement = apply(cmd)
    if (baseRequirement.isEmpty) baseRequirement

    else if (cmd.host.address == null || cmd.host.address.isEmpty) "host\\ip is required"
    else ""
  }

  def update(cmd:Command):String = create(cmd)

}
