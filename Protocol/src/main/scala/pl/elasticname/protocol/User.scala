package pl.elasticname.protocol

/**
  * Created by explorer on 03.02.2018.
  */

class User(val id: Int,
           val user:String,
           val accessType:String,
           val priceList:Int,
           val balance: Float,
           val dns:List[String],
           val dnsIp:List[String])