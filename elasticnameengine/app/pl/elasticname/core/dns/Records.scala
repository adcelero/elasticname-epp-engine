package pl.elasticname.core.dns

import scala.util.matching.Regex

object Records {

  val zoneRecord:Regex = """^\s*([^\s]+)\s+([0-9]+)\s+([^\s]+)\s+([^\s]+)\s+([^\s]+)\s*$""".r.anchored

  def asRecord(zoneline:String):Option[Record] = {

    zoneline match {
      case zoneRecord(domain, ttl, recordClass, recordType, content) =>
        Some(new Record(domain = domain, ttl = ttl.toInt, recordClass = recordClass, recordType = recordType, content = content))

      case _ => None
    }
  }

  val A = new Record("A")

  val MX = new Record("MX")

  val NS = new Record("NS")

}
