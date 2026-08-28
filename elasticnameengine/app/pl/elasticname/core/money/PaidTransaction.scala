package pl.elasticname.core.money

import pl.elasticname.protocol.Command
import pl.elasticname.core.model.{Price, Pricelist, Users}
import pl.elasticname.core.money.PaidTransactionResult._

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

/**
  * Created by explorer on 25.10.2017.
  */
class PaidTransaction {

  def apply(cmd:Command): Future[Int] = {
    if (cmd.name.startsWith("domain")) payFor(cmd)
    else notDomainRelated(cmd)
  }

  def withdraw(cmd:Command): Future[Int] = {
    if (cmd.name.startsWith("domain")) refundFor(cmd)
    else Future.successful(Paid)
  }

  private def notDomainRelated(cmd:Command):Future[Int] = {
    Users.pay(cmd.user, Price(0, "", 0, 0, cmd.name), cmd) map {
      case true => Paid

      case false => TransactionError
    }
  }

  private def refundFor(cmd:Command):Future[Int] = domainRelated(cmd) { price => Users.refund(cmd.user, price, cmd) }

  private def payFor(cmd:Command):Future[Int] = domainRelated(cmd) { price => Users.pay(cmd.user, price, cmd) }

  private def domainRelated(cmd:Command)(transaction:Price => Future[Boolean]):Future[Int] = {

    Pricelist.forTransaction(cmd, cmd.user) flatMap {

      case price if price.nonEmpty && price.get.nett <= cmd.user.balance => transaction(price.get) map {
        case true => Paid

        case false => TransactionError
      }

      case price if price.nonEmpty && price.get.nett > cmd.user.balance => Future.successful(InsufficientFunds)

      case price if price.isEmpty => Future.successful(PriceNotSet)

    }
  }
}
