package pl.elasticname.core.dns

class ZoneDefinition(val domain:String, var records:Traversable[Record]) {

  private val nonNsRecords = records.filter(_.recordType != "NS").groupBy(record => s"${record.domain}${record.recordClass}${record.recordType}").values.map(_.head)

  private val nsRecords = records.filter(_.recordType == "NS").groupBy(record => s"${record.domain}${record.recordClass}${record.recordType}${record.content}").values.map(_.head)

  records = nsRecords ++ nonNsRecords
}
