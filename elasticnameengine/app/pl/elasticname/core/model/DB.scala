package pl.elasticname.core.model

import slick.jdbc.MySQLProfile.api._

/**
  * Created by explorer on 03.02.2018.
  */
object DB {

  lazy implicit val db:Database = Database.forConfig("db")

}
