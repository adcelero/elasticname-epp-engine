package pl.elasticname.protocol.syntax

object NameExtensions {

  implicit class DomainNameExtensions(domainName:String) {

    def headLevel:String = domainName.substring(0, domainName.indexOf("."))

    def tailLevel:String = domainName.substring(domainName.indexOf("."))

    def tld:String = domainName.split("\\.").last

    def isIDN:Boolean = "[^a-z0-9\\-.]".r.unanchored.findFirstIn(domainName.toLowerCase).nonEmpty
  }
}
