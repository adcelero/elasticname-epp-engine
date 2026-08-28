package pl.elasticname.core.money

object PaidTransactionResult extends Enumeration {

  val Paid:Int = 1

  val InsufficientFunds:Int = 0

  val TransactionError:Int = -1

  val PriceNotSet:Int = -2
}

