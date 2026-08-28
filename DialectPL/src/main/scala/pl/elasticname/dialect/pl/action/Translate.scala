package pl.elasticname.dialect.pl.action

import org.slf4j.LoggerFactory
import pl.elasticname.dialect.pl.epp
import pl.elasticname.protocol.{Command, RegistryParams}
import play.api.libs.json.{JsValue, Json}

import scala.xml._

/**
  * Created by explorer on 06.11.2017.
  */
object Translate {

  val log = LoggerFactory.getLogger("commandlog")

  def apply(cmd: Command): Elem = {

    val cmdXml = cmd.name match {
      case "domainInfo" => epp.domain.Info.write(cmd)
      case "domainCheck" => epp.domain.Check.write(cmd)
      case "domainRegister" => epp.domain.Create.write(cmd)
      case "domainRegisterNoCheck" => epp.domain.Create.write(cmd)
      case "domainBook" => epp.domain.Create.book(cmd)
      case "domainTransfer" => epp.domain.Transfer.write(cmd)
      case "domainRenew" => epp.domain.Renew.write(cmd)
      case "domainReactivate" => epp.domain.Renew.writeWithReactivate(cmd)

      case "changeRegistrant" => epp.domain.Update.changeContact(cmd)
      case "autoRenewDisable" => epp.domain.Renew.autoRenewDisable(cmd)
      case "domainDelegate" => epp.domain.Update.delegate(cmd)

      case "contactCreate" => epp.contact.Create.write(cmd)
      case "contactInfo" => epp.contact.Info.write(cmd)
      case "contactDelete" => epp.contact.Delete.write(cmd)

      case "hostCreate" => epp.host.Create.write(cmd)
      case "hostInfo" => epp.host.Info.write(cmd)
      case "hostUpdate" => epp.host.Update.write(cmd)

      case "RegistrarBalance" => epp.root.Balance(cmd)
      case "ListDomains" => epp.report.Domains.write(cmd)
      case "GetReport" => epp.report.Get.id(cmd)

      case _ => <epp></epp>
    }

    log.info("-> {} ", cmdXml)

    cmdXml
  }

  def apply(response: String):Elem = {
    try {
      XML.loadString(response)
    } catch {

      case ex: Exception =>
        <response>
          <result code="2001">
            <extValue>
              <reason lang="en">{ex.getMessage}</reason>
            </extValue>
          </result>
        </response>

    }
  }

  def apply(cmd:Elem):Elem = {
    log.info("-> {}", cmd)

    cmd
  }

  def apply(response:NodeSeq):JsValue = {
    if (response \ "resData" \ "infData" nonEmpty) epp.domain.Info.read(response \ "resData" \ "infData" head)
    else if (response \ "resData" \ "chkData" nonEmpty) epp.domain.Check.read(response \ "resData" \ "chkData" head)
    else if (response \ "resData" \ "trnData" nonEmpty) epp.domain.Transfer.read(response \ "resData" \ "trnData" head)
    else if (response \ "extension" \ "reportData" \ "paymentFundsDataRsp" nonEmpty) epp.root.Balance.read(response head)
    else if (response \ "resData" \ "renData" nonEmpty) epp.domain.Renew.read(response \ "resData" \ "renData" head)
    else if (response \ "resData" \ "creData" nonEmpty) {

      (response \ "resData" \ "creData").head.prefix match {
        case "domain" => epp.domain.Create.read(response \ "resData" \ "creData" head)
        case "contact" => epp.contact.Create.read(response \ "resData" \ "creData" head)
        case "host" => epp.host.Create.read(response \ "resData" \ "creData" head)
        case _ => Json.obj("success" -> true, "msg" -> (response \ "result" \ "msg").text)
      }

    } else Json.obj("success" -> true, "msg" -> (response \ "result" \ "msg").text )
  }

}
