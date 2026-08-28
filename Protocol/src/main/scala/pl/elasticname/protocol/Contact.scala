package pl.elasticname.protocol

import java.util.Date

/**
  * Created by explorer on 19.02.2018.
  */
class Contact(var idRegistry:String,
              val status:Option[String] = None,
              var name:String = "",
              var organization: Option[String] = None,
              var street: Option[String] = None,
              var postalInfo: Option[String] = None,
              var city: Option[String] = None,
              var countryCode: Option[String] = None,
              var phone: Option[String] = None,
              var fax: Option[String] = None,
              var email: Option[String] = None,
              var clientID: String = "",
              var dateCreated: Option[Date] = None,
              var updateClientID: Option[String] = None,
              var dateUpdated: Option[Date] = None,
              var dateTransfered: Option[Date] = None,
              var authinfo:String = "") {

}
