package pl.elasticname.core.model

import java.util.Base64

import com.google.inject.{Inject, Singleton}
import org.apache.commons.codec.digest.DigestUtils
import pl.elasticname.protocol.{Command, Domain, User}
import slick.jdbc.GetResult
import slick.jdbc.MySQLProfile.api._

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

/**
  * Created by explorer on 24.10.2017.
  */
object Users {

  implicit val parser = GetResult(user => new User(
    id = user.nextInt,
    user = user.nextString,
    accessType = user.nextString,
    priceList = user.nextInt,
    balance = user.nextFloat,
    dns = {
      val dns = user.nextStringOption
      if (dns.isDefined) dns.get.split(";").toList
      else List[String]()
    },
    dnsIp = {
      val dnsIp = user.nextStringOption
      if (dnsIp.isDefined) dnsIp.get.split(";").toList
      else List[String]()
    }
  ))

  /**
    * Authenticate User by userName and password
    *
    * @param user
    * @param password
    * @return
    */
  def byNamePwd(user:String, password:String):Future[Option[User]] = {

    DB.db.run(
      sql"""
         select id, user, access_type, pricelist_id, balance, default_dns, default_dns_ip
         from users where user=$user and `password`=md5($password)
        """.as[User].headOption
    )
  }

  /**
    * Authenticate User by userName and single-use nonce hash
    *
    * @param user
    * @param nonce
    * @return
    */
  def byNameNonce(user:String, nonce:String):Future[Option[User]] = {
    for {
      user <- DB.db.run(
        sql"""
         select id, user, access_type, pricelist_id, balance, default_dns, default_dns_ip
         from users where user=$user and nonce=$nonce
        """.as[User].headOption
      )

      removeNonce <- DB.db.run(sqlu"update users set nonce='' where nonce=$nonce").map(saved => saved > 0)
    } yield user
  }

  def byId(id: Int): Future[Option[User]] = {

    DB.db.run(
      sql"""
         select id, user, access_type, pricelist_id, balance, default_dns, default_dns_ip
         from users where id=$id
        """.as[User].headOption
    )
  }

  def byName(name: String): Future[Option[User]] = {

    DB.db.run(
      sql"""
         select id, user, access_type, pricelist_id, balance, default_dns, default_dns_ip
         from users where user=$name
        """.as[User].headOption
    )
  }

  def pay(user:User, price: Price, cmd:Command):Future[Boolean] = {

    val balanceAfterTrans = user.balance - price.nett

    for {
      balanceSubtracted <- DB.db.run(sqlu"""
         update users set balance=balance-${price.nett} where id=${user.id}
        """)
      transactionSaved <- DB.db.run(
        sqlu"""
           insert into transactions set
           user_id=${user.id},
           domain=${cmd.domain.name},
           action_type=${cmd.name},
           transation_time=now(),
           price_net=${price.nett},
           price_gross=${price.gross},
           balance_aftertrans=$balanceAfterTrans
            """)
    } yield balanceSubtracted > 0 && transactionSaved > 0
  }

  def refund(user:User, price: Price, cmd:Command):Future[Boolean] = {

    val balanceAfterTrans = user.balance - price.nett

    for {
      balanceAdded <- DB.db.run(sqlu"""
         update users set balance=balance+${price.nett} where id=${user.id}
        """)
      transactionSaved <- DB.db.run(
        sqlu"""
           insert into transactions set
           user_id=${user.id},
           domain=${cmd.domain.name},
           action_type='refund',
           transation_time=now(),
           price_net=${price.nett * -1},
           price_gross=${price.gross * -1},
           balance_aftertrans=$balanceAfterTrans
            """)
    } yield balanceAdded > 0 && transactionSaved > 0
  }

  def getNonce(email:String, length:Option[Int]):Future[String] = {

    val fullCode = DigestUtils.sha256Hex(
      System.currentTimeMillis() + email + Base64.getEncoder.encodeToString(email.getBytes)
    )
    val nonce = if (length.isDefined) fullCode.substring(0, length.get) else fullCode

    DB.db.run(
      sqlu"""
            update users set
            nonce=$nonce
            where user=$email
        """
    ).map(saved => nonce)
  }

  def create(email:String, password:String):Future[Int] = {
    for {
      created <- DB.db.run(
        sqlu"""
         insert into users set
         user=$email,
         password=md5($password),
         access_type='web',
         pricelist_id=2,
         balance=0
        """
      ).map(saved => saved > 0)

      userID <- DB.db.run(
        sql"""
           select id from users where user=$email
          """.as[Int].head
      )

    } yield userID
  }

  def change(password:String, forEmail:String):Future[Boolean] = {
    DB.db.run(
      sqlu"""
         update users set password=md5($password) where user=$forEmail
        """
    ).map(saved => saved >= 0)
  }
}
