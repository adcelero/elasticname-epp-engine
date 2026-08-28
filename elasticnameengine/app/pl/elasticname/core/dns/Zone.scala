package pl.elasticname.core.dns

import java.nio.file.{Files, Path, Paths, StandardOpenOption}
import java.util.Date
import org.slf4j.LoggerFactory

object Zone {

  private val log = LoggerFactory.getLogger("dns")

  def apply(forDomain:String, records: Record*):ZoneDefinition = new ZoneDefinition(forDomain, records)

  def apply(forDomain:String, records: Traversable[Record]):ZoneDefinition = new ZoneDefinition(forDomain, records)

  def saveTo(zoneFile:Path, zone:ZoneDefinition):Boolean = {

    val nsRecord = zone.records.find(record => record.recordType == "NS").map(record => record.content).getOrElse("ns1.adcelero.pl.")

    val zoneContent = s"""
                        |$$TTL 14400
                        |@       IN      SOA     $nsRecord      adcelero.pl. (
                        |                                                ${new Date().formatted("%ty%1$tm%1$td%1$tH")}
                        |                                                14400
                        |                                                3600
                        |                                                1209600
                        |                                                86400 )
                      """.stripMargin + "\n" + zone.records.map(record => record.toString).mkString("\n")

    if (zoneFile.getParent != null && !Files.exists(zoneFile.getParent)) {
      try {
        Files.createDirectories(zoneFile.getParent)
      } catch {
        case e: Exception => log.warn(s"Could not create directories for zone file $zoneFile: ${e.getMessage}")
      }
    }

    Files.write(zoneFile, zoneContent.getBytes).toFile.isFile
  }

  def ensureNamedConfEntry(domain: String, zoneFilePath: String, namedConfLocalPath: String = "/etc/bind/named.conf.local"): Boolean = {
    try {
      val confPath = Paths.get(namedConfLocalPath)
      if (!Files.exists(confPath)) {
        if (confPath.getParent != null && !Files.exists(confPath.getParent)) {
          Files.createDirectories(confPath.getParent)
        }
        Files.createFile(confPath)
      }

      val content = new String(Files.readAllBytes(confPath), "UTF-8")
      val cleanDomain = domain.stripSuffix(".")
      val zoneSignature = s"""zone "$cleanDomain""""
      val zoneSignatureDot = s"""zone "$cleanDomain.""""

      if (!content.contains(zoneSignature) && !content.contains(zoneSignatureDot)) {
        val entry = s"""\nzone "$cleanDomain" {\n    type master;\n    file "$zoneFilePath";\n};\n"""
        Files.write(confPath, entry.getBytes("UTF-8"), StandardOpenOption.APPEND)
        log.info(s"Added zone $cleanDomain to $namedConfLocalPath")
      }
      true
    } catch {
      case e: Exception =>
        log.warn(s"Could not update named.conf.local for domain $domain: ${e.getMessage}")
        false
    }
  }

  def reloadBind(domain: String = ""): Boolean = {
    try {
      val cleanDomain = domain.stripSuffix(".")
      val cmd = if (cleanDomain.nonEmpty) s"rndc reload $cleanDomain" else "rndc reload"
      log.info(s"Executing BIND reload: $cmd")
      val process = Runtime.getRuntime.exec(cmd)
      val exitCode = process.waitFor()
      if (exitCode == 0) {
        log.info(s"BIND reload succeeded for $cleanDomain")
        true
      } else {
        log.warn(s"rndc exited with code $exitCode for $cleanDomain")
        false
      }
    } catch {
      case e: Exception =>
        log.warn(s"BIND reload graceful fallback (rndc not available or permission denied): ${e.getMessage}")
        false
    }
  }
}
