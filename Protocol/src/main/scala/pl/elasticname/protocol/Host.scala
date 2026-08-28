package pl.elasticname.protocol

import java.util.Date

/**
  * Created by explorer on 19.02.2018.
  */
class Host (val name:String, val status: Option[String] = None, val address:String = "",
            val oldAddress:Option[String] = None,
            val clientID: Option[String] = None, val dateCreated:Option[Date] = None,
            val updateClientID: Option[String] = None, val dateUpdated: Option[Date] = None,
            val dateTransfered: Option[Date] = None) {

}
