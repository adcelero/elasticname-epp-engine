package pl.elasticname.core


import com.google.inject.{Inject, Singleton}
import play.api.libs.json.{JsObject, JsValue, Json}
import pl.elasticname.protocol.Command
import pl.elasticname.core.money.{PaidTransaction, PaidTransactionResult}
import pl.elasticname.core.money.PaidTransactionResult._
import pl.elasticname.protocol.syntax.JsExpressions._

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

/**
  * Created by explorer on 21.12.16.
  */
@Singleton
class Executor @Inject() (
                           payment: PaidTransaction,
                           registry: RegistryFactory
                         ) {

  def apply(cmd:Command):Future[JsValue] = {

    payment(cmd) flatMap {

        case Paid => registry.run(cmd).flatMap {

          case response:JsValue if response is "success" => Future.successful(response)

          case response:JsValue => payment.withdraw(cmd).map { withdrawn => response }
        }

          /*
          jezeli znajdzie sie rejestr (aktor) dla domeny to wysylamy Command i oczekujemy odpowiedzi Future[JsValue]
          dialekt posiada aktor obslugi rejestru i transport, laczy sie z rejestrem i komunikuje loguje czy wylogowuje wg
          zasad okreslonych dla danego rejestru

          jezeli rejestr nie byl na dana chwile dostepny - rdzen powinien zapisac komende do ponownego wykonania w bazie.
          Dialekt powinien uznac komende za wykonana jezeli otrzyma odpowiedz przewidziana w dokumentacji rejestru
           */

        case TransactionError => Future.successful(Json.obj(
          "success" -> false, "msg" -> "Execution error - error processing transaction"
        ))
        case PriceNotSet => Future.successful(Json.obj(
          "success" -> false, "msg" -> s"Execution error - Price for command ${cmd.name} is not set"
        ))
        case InsufficientFunds => Future.successful(Json.obj(
          "success" -> false, "msg" -> "Execution error - insufficient funds"
        ))
    }

  }
}
