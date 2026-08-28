package pl.elasticname.dialect.pl.validator

import java.net.IDN

import pl.elasticname.protocol.Command
import pl.elasticname.protocol.syntax.NameExtensions._

/**
  * Created by explorer on 22.10.2017.
  */
object Domain {

  private val regexDomain = """^(xn--)*([a-z0-9]+(-[a-z0-9]+)*\.)+[a-z]{2,}$""".r

  def apply(cmd:Command):String = {
    val asciiDomainName = if (cmd.domain.name.isIDN) IDN.toASCII(cmd.domain.name) else cmd.domain.name
    if (regexDomain.findFirstIn(asciiDomainName).isEmpty) return "domain\\name has wrong format"

    ""
  }

  def info(cmd:Command):String = apply(cmd)

  def check(cmd:Command):String = apply(cmd)

  def create(cmd:Command):String = {
    val baseRequirement = apply(cmd)
    if (baseRequirement != "") return baseRequirement
    if (cmd.domain.ns1.isEmpty) return "domain\\ns1 is empty"
    if (cmd.domain.ns2.isEmpty) return "domain\\ns2 is empty"

    if (cmd.domain.registrant.isEmpty) return "domain\\registrant must be defined"

    ""
  }

  def book(cmd:Command):String = {
    val baseRequirement = apply(cmd)
    if (baseRequirement != "") return baseRequirement
    if (cmd.domain.ns1.isEmpty) return "domain\\ns1 is empty"
    if (cmd.domain.ns2.isEmpty) return "domain\\ns2 is empty"

    if (cmd.domain.registrant.isEmpty) return "domain\\registrant must be defined"

    ""
  }

  def renew(cmd:Command):String = {
    val baseRequirement = apply(cmd)
    if (baseRequirement.nonEmpty) return baseRequirement

    if (cmd.domain.registrant.isEmpty) return "domain\\registrant must be defined"

    ""
  }

  def transfer(cmd:Command):String = {
    val baseRequirement = apply(cmd)
    if (baseRequirement.nonEmpty) return baseRequirement

    if (cmd.domain.authinfo.isEmpty || cmd.domain.authinfo.get.trim.isEmpty) return "domain\\authinfo must be defined"

    ""
  }

  def changeRegistrant(cmd:Command):String = {
    val baseRequirement = apply(cmd)
    if (baseRequirement != "") return baseRequirement

    if (cmd.domain.registrant.isEmpty) return "domain\\registrant must be defined"

    ""
  }

  def delegate(cmd:Command):String = {
    val baseRequirement = apply(cmd)
    if (baseRequirement != "") return baseRequirement

    ""
  }
}
