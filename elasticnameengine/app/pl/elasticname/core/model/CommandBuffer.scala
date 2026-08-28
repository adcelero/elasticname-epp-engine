package pl.elasticname.core.model

import pl.elasticname.protocol.Command
import play.api.libs.json.Json
import slick.jdbc.MySQLProfile.api._

/**
  * Created by explorer on 03.11.2017.
  */
object CommandBuffer {

  def save(cmd: Command) = {

    DB.db.run(
      sqlu"""insert into command_buffer set
            saved=now(),
            registry=${cmd.domain.domainTld},
            command=${Json.stringify(cmd.raw)}
          """
    )
  }

}
