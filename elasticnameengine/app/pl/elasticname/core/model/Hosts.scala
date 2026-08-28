package pl.elasticname.core.model


import java.sql.Timestamp
import java.util.Date

import pl.elasticname.protocol.{Command, Host}
import slick.jdbc.GetResult
import slick.jdbc.MySQLProfile.api._

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

/**
  * Created by explorer on 25.02.2018.
  */
object Hosts {

  private implicit val hostMapper = GetResult(host => {
    host.nextInt

    new Host(
    name = host.nextString,
      status = host.nextStringOption,
      address = host.nextString,
      clientID = host.nextStringOption,
      dateCreated = host.nextDateOption,
      updateClientID = host.nextStringOption,
      dateUpdated = host.nextDateOption,
      dateTransfered = host.nextDateOption
  )})

  def byName(name:String):Future[Option[Host]] = {
    DB.db.run(
      sql"""
           |select * from hosts where name=$name
         """.stripMargin.as[Host].headOption
    )
  }

  def saveFrom(cmd:Command, dateSaved:Timestamp):Future[Boolean] = {
    DB.db.run(
      sqlu"""
            insert into hosts set
            name=${cmd.host.name},
            address=${cmd.host.address},
            date_created=$dateSaved,
            client_id='software'
          """
    ).map(saved => saved > 0)
  }

  def updateByName(name:String, address:String):Future[Boolean] = {
    DB.db.run(
      sqlu"""
         update hosts set
         address=$address
         where name=$name
        """
    ).map(saved => saved > 0)
  }

}
