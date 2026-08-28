package pl.elasticname.core.dns

class Record(val recordType:String, val ttl:Int = 14400, val recordClass:String = "IN",
             var domain:String = "", var content:String = "") {

  def apply(domain:String, content:String):Record = {
    this.domain = domain
    this.content = content

    new Record(recordType, ttl, recordClass, domain, content)
  }

  override def toString:String = {
    s"$domain     $ttl      $recordClass      $recordType     $content"
  }
}

