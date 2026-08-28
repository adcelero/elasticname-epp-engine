package pl.elasticname.dialect.pl.action

import org.slf4j.LoggerFactory
import play.api.libs.json.{JsValue, Json}

import scala.xml.Elem

/**
  * Created by explorer on 07.11.2017.
  */
object Read {

  val log = LoggerFactory.getLogger("commandlog")

  def apply(rawResponse: String):JsValue = {
    log.info("<- {}", rawResponse)

    apply(Translate(rawResponse))
  }

  def apply(epp: Elem):JsValue = {
    (epp \\ "response" \ "result" \ "@code").headOption.map(_.text).getOrElse("") match {
      case "1000" => Translate(epp \\ "response")
      case "1001" => Translate(epp \\ "response")
      case "1300" => Translate(epp \\ "response")
      case "1301" => Translate(epp \\ "response")
      case "1302" => Translate(epp \\ "response")
      case "1500" => Translate(epp \\ "response")

      case "2002" => Json.obj(
        "success" -> false,
        "relogin" -> true,
        "msg" -> s"Registry.pl: ${(epp \\ "response" \ "result" \ "msg").text}"
      )
      case "2004" => Json.obj(
        "success" -> false,
        "msg" -> (
          "Registry.pl: " + (epp \\ "result" \ "value").text + " - " +
            (epp \\ "result" \ "extValue" \ "reason").text
          )
      )
      case "2200" => epp \\ "result" \ "extValue" \ "value" \ "reasonCode" match {
        case reason if reason.nonEmpty && reason.head.text == "6004" => Json.obj(
          "success" -> false,
          "changePassword" -> true,
          "msg" -> s"Registry.pl: ${(epp \\ "reason").text}"
        )
        case _ => Json.obj(
          "success" -> false, "msg" -> s"Registry.pl: ${(epp \\ "msg").text}"
        )
      }

      case "2306" => Json.obj(
        "success" -> false, "msg" -> ("Registry.pl: " + (epp \\ "result" \ "extValue" \ "reason").text)
      )

      case errCode:String if scala.util.Try(errCode.toInt).getOrElse(2001) > 2000 => Json.obj(
        "success" -> false, "msg" -> ("Registry.pl: " + (epp \\ "result" \ "extValue" \ "reason").text)
      )

      case _ => Json.obj("success" -> false, "msg" -> "Parse error - error understanding response")
    }
  }
}
